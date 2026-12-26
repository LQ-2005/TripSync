package edu.cst3492.tripsync.itinerary;

import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.JsonText;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.DestinationEntity;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * M07 itinerary: independent items, three level validation, optimistic concurrency and history.
 *
 * <p>Every write goes through {@link TripWriteGuard}, so the schedule is re-checked against the latest
 * committed state inside a short transaction that locks the trip row. Manual edits and planning
 * output share the same rules.
 */
@ApplicationScoped
public class ItineraryService {

    public record PointInput(Long cityId, String place, LocalDateTime local, String zone, String offset) {
    }

    public record SlotInput(Long proposalId, PointInput start, PointInput end, String notes,
                            List<String> acknowledge) {

        public List<String> acknowledged() {
            return acknowledge == null ? List.of() : acknowledge;
        }
    }

    public record CheckResult(List<ScheduleValidator.Warning> warnings, long planVersion) {
    }

    public record ShiftOutcome(List<Long> moved, List<Long> unscheduled, List<String> warnings) {
    }

    @PersistenceContext
    private EntityManager em;

    @Inject
    private TripWriteGuard guard;

    @Inject
    private AccessGuard access;

    @Inject
    private Idempotency idempotency;

    @Inject
    private NoticeService notices;

    @Inject
    private Clock clock;

    public List<OccurrenceEntity> items(long tripId) {
        return em.createQuery("select o from OccurrenceEntity o where o.tripId = :trip order by o.startUtc",
                        OccurrenceEntity.class)
                .setParameter("trip", tripId)
                .getResultList();
    }

    public List<TripChangeEntity> history(long tripId) {
        return em.createQuery("select c from TripChangeEntity c where c.tripId = :trip "
                        + "order by c.happenedAt desc, c.id desc",
                        TripChangeEntity.class)
                .setParameter("trip", tripId)
                .setMaxResults(200)
                .getResultList();
    }

    /** Lightweight history with actor names, newest first. */
    public List<Views.History> historyViews(long tripId) {
        List<Views.History> views = new ArrayList<>();
        for (TripChangeEntity change : history(tripId)) {
            AccountEntity account = change.actor == null ? null : em.find(AccountEntity.class, change.actor);
            views.add(ItineraryViews.history(change, account == null ? "system" : account.displayName));
        }
        return views;
    }

    /** Read only check of a proposed slot against the latest schedule. */
    public CheckResult validate(long tripId, SlotInput slot, Long editingItemId) {
        TripEntity trip = access.requireTrip(tripId);
        requireDates(trip);
        ProposalEntity proposal = requireProposal(tripId, slot.proposalId());
        List<ScheduleValidator.Entry> entries = entries(tripId, editingItemId);
        entries.add(candidate(tripId, editingItemId, proposal, slot));
        List<ScheduleValidator.Warning> warnings = ScheduleValidator.validate(entries, trip.startDay, trip.endDay);
        return new CheckResult(warnings, trip.planRev);
    }

    /** Validation of the schedule as it stands; used by the review and publication checks. */
    public List<ScheduleValidator.Warning> currentWarnings(long tripId) {
        TripEntity trip = access.requireTrip(tripId);
        return ScheduleValidator.validate(entries(tripId, null), trip.startDay, trip.endDay);
    }

    /** Advisory suggestions (empty and dense days) for the review page. */
    public List<ScheduleValidator.Warning> currentSuggestions(long tripId) {
        TripEntity trip = access.requireTrip(tripId);
        return ScheduleValidator.suggestions(entries(tripId, null), trip.startDay, trip.endDay);
    }

    public OccurrenceEntity add(long tripId, long accountId, SlotInput slot, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireMember(trip, accountId);
            requireScheduleEditable(trip);
            requireDates(trip);

            String replay = idempotency.replay(accountId, "addItem", key, fingerprint);
            if (replay != null) {
                // The receipt may outlive the item it points at (for example after a delete).
                // Resolve it through the same guard so a missing item becomes a clear 404.
                return requireItem(tripId, Long.parseLong(replay));
            }

            ProposalEntity proposal = requireProposal(tripId, slot.proposalId());
            ScheduleValidator.Entry candidate = candidate(tripId, null, proposal, slot);
            if (trip.state == TripState.ONGOING) {
                requireFuture(candidate.startUtc());
            }

            List<ScheduleValidator.Entry> entries = entries(tripId, null);
            entries.add(candidate);
            List<ScheduleValidator.Warning> warnings =
                    ScheduleValidator.validate(entries, trip.startDay, trip.endDay);
            rejectErrors(warnings);
            requireAcknowledgement(warnings, slot);

            OccurrenceEntity entity = new OccurrenceEntity();
            entity.tripId = tripId;
            entity.proposalId = proposal.id;
            entity.fromCity = slot.start().cityId();
            entity.toCity = slot.end().cityId();
            entity.fromPlace = slot.start().place().trim();
            entity.toPlace = slot.end().place().trim();
            entity.startLocal = candidate.startLocal();
            entity.endLocal = candidate.endLocal();
            entity.startZone = slot.start().zone();
            entity.endZone = slot.end().zone();
            entity.startUtc = candidate.startUtc();
            entity.endUtc = candidate.endUtc();
            entity.notes = slot.notes();
            entity.rev = 1;
            em.persist(entity);
            em.flush();

            trip.planRev++;
            trip.reviewRev++;
            recordChange(trip, accountId, "ADD_ITEM", entity.id, null, describe(entity),
                    TripChangeEntity.SOURCE_MANUAL);
            notices.notifyMembers(trip, accountId, NoticeService.INTRATRIP, "/trips/" + trip.id + "#plan");
            idempotency.record(accountId, "addItem", key, fingerprint, String.valueOf(entity.id));
            return entity;
        });
    }

    public OccurrenceEntity edit(long tripId, long accountId, long itemId, SlotInput slot, long expectedVersion) {
        return guard.inTrip(tripId, trip -> {
            requireMember(trip, accountId);
            requireScheduleEditable(trip);
            requireDates(trip);

            OccurrenceEntity entity = requireItem(tripId, itemId);
            if (entity.rev != expectedVersion) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The item changed since it was loaded.", entity.rev);
            }
            ProposalEntity proposal = requireProposal(tripId, slot.proposalId());
            ScheduleValidator.Entry candidate = candidate(tripId, itemId, proposal, slot);
            if (trip.state == TripState.ONGOING) {
                requireFuture(entity.startUtc);
                requireFuture(candidate.startUtc());
            }

            List<ScheduleValidator.Entry> entries = entries(tripId, itemId);
            entries.add(candidate);
            List<ScheduleValidator.Warning> warnings =
                    ScheduleValidator.validate(entries, trip.startDay, trip.endDay);
            rejectErrors(warnings);
            requireAcknowledgement(warnings, slot);

            String before = describe(entity);
            entity.proposalId = proposal.id;
            entity.fromCity = slot.start().cityId();
            entity.toCity = slot.end().cityId();
            entity.fromPlace = slot.start().place().trim();
            entity.toPlace = slot.end().place().trim();
            entity.startLocal = candidate.startLocal();
            entity.endLocal = candidate.endLocal();
            entity.startZone = slot.start().zone();
            entity.endZone = slot.end().zone();
            entity.startUtc = candidate.startUtc();
            entity.endUtc = candidate.endUtc();
            entity.notes = slot.notes();
            entity.rev++;

            trip.planRev++;
            trip.reviewRev++;
            recordChange(trip, accountId, "EDIT_ITEM", entity.id, before, describe(entity),
                    TripChangeEntity.SOURCE_MANUAL);
            notices.notifyMembers(trip, accountId, NoticeService.INTRATRIP, "/trips/" + trip.id + "#plan");
            return entity;
        });
    }

    public void remove(long tripId, long accountId, long itemId, long expectedVersion) {
        guard.inTrip(tripId, trip -> {
            requireMember(trip, accountId);
            requireScheduleEditable(trip);

            OccurrenceEntity entity = requireItem(tripId, itemId);
            if (entity.rev != expectedVersion) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The item changed since it was loaded.", entity.rev);
            }
            if (trip.state == TripState.ONGOING) {
                requireFuture(entity.startUtc);
            }
            String before = describe(entity);
            em.remove(entity);

            trip.planRev++;
            trip.reviewRev++;
            recordChange(trip, accountId, "REMOVE_ITEM", itemId, before, null, TripChangeEntity.SOURCE_MANUAL);
            notices.notifyMembers(trip, accountId, NoticeService.INTRATRIP, "/trips/" + trip.id + "#plan");
            return null;
        });
    }

    /**
     * Moves every scheduled entry by the same number of days while keeping local wall times, drops
     * entries that fall outside the new range and keeps their proposals and votes. Runs inside the
     * caller's transaction.
     */
    @Transactional(Transactional.TxType.REQUIRED)
    public ShiftOutcome shift(TripEntity trip, LocalDate newStart, LocalDate newEnd) {
        long delta = ChronoUnit.DAYS.between(trip.startDay, newStart);
        List<Long> moved = new ArrayList<>();
        List<Long> unscheduled = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (OccurrenceEntity entity : items(trip.id)) {
            LocalDateTime movedStart = entity.startLocal.plusDays(delta);
            LocalDateTime movedEnd = entity.endLocal.plusDays(delta);
            if (movedStart.toLocalDate().isBefore(newStart) || movedStart.toLocalDate().isAfter(newEnd)) {
                em.remove(entity);
                unscheduled.add(entity.id);
                continue;
            }
            TimePointResolver.Resolved start =
                    TimePointResolver.resolveKeepingWallTime(movedStart, entity.startZone);
            TimePointResolver.Resolved end =
                    TimePointResolver.resolveKeepingWallTime(movedEnd, entity.endZone);
            if (!start.exact() || !end.exact()) {
                warnings.add("Item " + entity.id + " falls on a daylight saving change; verify its time.");
            }
            entity.startLocal = movedStart;
            entity.endLocal = movedEnd;
            entity.startUtc = start.utc();
            entity.endUtc = end.utc();
            entity.rev++;
            moved.add(entity.id);
        }
        return new ShiftOutcome(List.copyOf(moved), List.copyOf(unscheduled), List.copyOf(warnings));
    }

    private List<ScheduleValidator.Entry> entries(long tripId, Long excludeItemId) {
        List<OccurrenceEntity> items = items(tripId);
        Set<Long> proposalIds = new HashSet<>();
        for (OccurrenceEntity item : items) {
            proposalIds.add(item.proposalId);
        }
        Map<Long, ProposalEntity> proposals = proposals(proposalIds);

        List<ScheduleValidator.Entry> entries = new ArrayList<>();
        for (OccurrenceEntity item : items) {
            if (excludeItemId != null && excludeItemId.equals(item.id)) {
                continue;
            }
            entries.add(toEntry(item, proposals.get(item.proposalId)));
        }
        return entries;
    }

    private Map<Long, ProposalEntity> proposals(Set<Long> ids) {
        Map<Long, ProposalEntity> byId = new HashMap<>();
        if (ids.isEmpty()) {
            return byId;
        }
        List<ProposalEntity> found = em.createQuery("select p from ProposalEntity p where p.id in :ids",
                        ProposalEntity.class)
                .setParameter("ids", ids)
                .getResultList();
        for (ProposalEntity proposal : found) {
            byId.put(proposal.id, proposal);
        }
        return byId;
    }

    private ScheduleValidator.Entry toEntry(OccurrenceEntity item, ProposalEntity proposal) {
        return new ScheduleValidator.Entry(
                item.id, item.proposalId,
                proposal == null ? null : proposal.category,
                item.startUtc, item.endUtc, item.startLocal, item.endLocal,
                item.fromCity, item.fromPlace,
                coordinates(item.fromPlace, proposal, true), coordinates(item.fromPlace, proposal, false),
                item.toCity, item.toPlace,
                coordinates(item.toPlace, proposal, true), coordinates(item.toPlace, proposal, false),
                proposal == null ? List.of() : edu.cst3492.tripsync.shared.Hours.decode(proposal.openingHours));
    }

    private ScheduleValidator.Entry candidate(long tripId, Long itemId, ProposalEntity proposal, SlotInput slot) {
        if (slot.start() == null || slot.end() == null) {
            throw ApiException.badRequest("INVALID_SLOT", "Provide both endpoints.", null);
        }
        requirePoint(tripId, slot.start(), "start");
        requirePoint(tripId, slot.end(), "end");

        TimePointResolver.Resolved start = TimePointResolver.resolve(
                slot.start().local(), slot.start().zone(), slot.start().offset(), "start.local");
        TimePointResolver.Resolved end = TimePointResolver.resolve(
                slot.end().local(), slot.end().zone(), slot.end().offset(), "end.local");

        return new ScheduleValidator.Entry(
                itemId, proposal.id, proposal.category,
                start.utc(), end.utc(), start.local(), end.local(),
                slot.start().cityId(), slot.start().place().trim(),
                coordinates(slot.start().place(), proposal, true), coordinates(slot.start().place(), proposal, false),
                slot.end().cityId(), slot.end().place().trim(),
                coordinates(slot.end().place(), proposal, true), coordinates(slot.end().place(), proposal, false),
                edu.cst3492.tripsync.shared.Hours.decode(proposal.openingHours));
    }

    /** Coordinates are only usable when the endpoint names the proposal's own place. */
    private BigDecimal coordinates(String place, ProposalEntity proposal, boolean latitude) {
        if (proposal == null || proposal.location == null || place == null) {
            return null;
        }
        if (!proposal.location.trim().equalsIgnoreCase(place.trim())) {
            return null;
        }
        return latitude ? proposal.latitude : proposal.longitude;
    }

    private void requirePoint(long tripId, PointInput point, String field) {
        if (point.cityId() == null) {
            throw ApiException.badRequest("INVALID_CITY", "Provide the city of the endpoint.", field + ".cityId");
        }
        if (point.place() == null || point.place().isBlank()) {
            throw ApiException.badRequest("INVALID_PLACE", "Provide the place of the endpoint.", field + ".place");
        }
        List<DestinationEntity> found = em.createQuery(
                        "select d from DestinationEntity d where d.id = :id and d.tripId = :trip "
                                + "and d.retiredAt is null",
                        DestinationEntity.class)
                .setParameter("id", point.cityId())
                .setParameter("trip", tripId)
                .getResultList();
        if (found.isEmpty()) {
            throw ApiException.notFound("CITY_NOT_FOUND", "The city is not part of this trip.");
        }
    }

    private ProposalEntity requireProposal(long tripId, Long proposalId) {
        if (proposalId == null) {
            throw ApiException.badRequest("INVALID_PROPOSAL", "Provide a proposal.", "proposalId");
        }
        ProposalEntity proposal = em.find(ProposalEntity.class, proposalId);
        if (proposal == null || proposal.tripId == null || proposal.tripId.longValue() != tripId || proposal.deleted) {
            throw ApiException.notFound("PROPOSAL_NOT_FOUND", "The proposal is not part of this trip.");
        }
        return proposal;
    }

    private OccurrenceEntity requireItem(long tripId, long itemId) {
        OccurrenceEntity entity = em.find(OccurrenceEntity.class, itemId);
        if (entity == null || entity.tripId == null || entity.tripId.longValue() != tripId) {
            throw ApiException.notFound("ITEM_NOT_FOUND", "The item is not part of this trip.");
        }
        return entity;
    }

    private MembershipEntity requireMember(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }

    private void requireScheduleEditable(TripEntity trip) {
        if (trip.state != TripState.SCHEDULING && trip.state != TripState.ONGOING) {
            throw ApiException.conflict("STATE_NOT_ALLOWED",
                    "The itinerary cannot be edited in this state.", null, null);
        }
    }

    private void requireDates(TripEntity trip) {
        if (!trip.hasDates()) {
            throw ApiException.conflict("DATES_NOT_SET", "Choose the trip dates first.", null, null);
        }
    }

    private void requireFuture(LocalDateTime utc) {
        if (!utc.isAfter(Times.now(clock))) {
            throw ApiException.conflict("PAST_ACTIVITY",
                    "Only activities that have not started can be changed.", null, null);
        }
    }

    private void rejectErrors(List<ScheduleValidator.Warning> warnings) {
        List<String> messages = warnings.stream()
                .filter(warning -> ScheduleValidator.LEVEL_ERROR.equals(warning.level()))
                .map(ScheduleValidator.Warning::message)
                .toList();
        if (!messages.isEmpty()) {
            throw ApiException.conflict("SCHEDULE_CONFLICT",
                    "The activity conflicts with the current schedule.", null, messages);
        }
    }

    private void requireAcknowledgement(List<ScheduleValidator.Warning> warnings, SlotInput slot) {
        List<String> missing = warnings.stream()
                .filter(warning -> ScheduleValidator.LEVEL_WARNING.equals(warning.level()))
                .map(ScheduleValidator.Warning::id)
                .filter(id -> !slot.acknowledged().contains(id))
                .toList();
        if (!missing.isEmpty()) {
            throw ApiException.conflict("ACK_REQUIRED", "Confirm the risks before saving.", null, missing);
        }
    }

    private void recordChange(TripEntity trip, long accountId, String action, Long itemId,
                              String before, String after, String source) {
        TripChangeEntity change = new TripChangeEntity();
        change.tripId = trip.id;
        change.actor = accountId;
        change.action = action;
        change.target = "item:" + itemId;
        change.source = source;
        change.beforeJson = before;
        change.afterJson = after;
        change.planRev = trip.planRev;
        change.happenedAt = Times.now(clock);
        em.persist(change);
    }

    private String describe(OccurrenceEntity entity) {
        return JsonText.object(
                "proposalId", String.valueOf(entity.proposalId),
                "start", Times.localMinutes(entity.startLocal),
                "end", Times.localMinutes(entity.endLocal),
                "startZone", entity.startZone,
                "endZone", entity.endZone,
                "fromPlace", entity.fromPlace,
                "toPlace", entity.toPlace);
    }
}
