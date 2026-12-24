package edu.cst3492.tripsync.trip;

import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.itinerary.ItineraryService;
import edu.cst3492.tripsync.itinerary.OccurrenceEntity;
import edu.cst3492.tripsync.itinerary.TripChangeEntity;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipStatus;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.JsonText;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * M02 trips: creation, dates, destinations, cancellation and logical deletion.
 *
 * <p>Dates, destinations and the candidate range are organiser only. A city that is still referenced
 * by a valid proposal or by a transport endpoint cannot be removed (Q1); it is retired instead, so
 * history keeps its reference.
 */
@ApplicationScoped
public class TripService {

    public record Stats(long created, long joined, long completed) {
    }

    public record CityInput(String name, String zone, Long id) {
    }

    public record NewTrip(String title, List<CityInput> cities, TripMode mode, LocalDate start,
                          LocalDate end, Integer days, String description, Long cover) {
    }

    public record EditTrip(String title, List<CityInput> cities, String zone, String description,
                           LocalDate windowStart, LocalDate windowEnd, Integer days, Long cover) {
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
    private ItineraryService itinerary;

    @Inject
    private NoticeService notices;

    @Inject
    private Clock clock;

    public Stats statistics(long accountId) {
        long created = em.createQuery("select count(t) from TripEntity t "
                        + "where t.creator = :id and t.deleted = false", Long.class)
                .setParameter("id", accountId)
                .getSingleResult();
        long joined = em.createQuery("select count(m) from MembershipEntity m "
                        + "where m.userId = :id and m.status = :status", Long.class)
                .setParameter("id", accountId)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getSingleResult();
        long completed = em.createQuery("select count(m) from MembershipEntity m, TripEntity t "
                        + "where m.userId = :id and m.tripId = t.id and m.status = :status "
                        + "and t.state = :state and t.deleted = false", Long.class)
                .setParameter("id", accountId)
                .setParameter("status", MembershipStatus.ACTIVE)
                .setParameter("state", TripState.COMPLETED)
                .getSingleResult();
        return new Stats(created, joined, completed);
    }

    public List<TripEntity> listFor(long accountId) {
        return em.createQuery("select t from TripEntity t, MembershipEntity m "
                        + "where m.tripId = t.id and m.userId = :id and m.status = :status "
                        + "and t.deleted = false order by t.createdAt desc",
                        TripEntity.class)
                .setParameter("id", accountId)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getResultList();
    }

    public List<DestinationEntity> destinations(long tripId) {
        List<DestinationEntity> all = em.createQuery("select d from DestinationEntity d where d.tripId = :trip",
                        DestinationEntity.class)
                .setParameter("trip", tripId)
                .getResultList();
        all.sort((first, second) -> {
            int left = first.ordinal == null ? Integer.MAX_VALUE : first.ordinal;
            int right = second.ordinal == null ? Integer.MAX_VALUE : second.ordinal;
            return left != right ? Integer.compare(left, right) : Long.compare(first.id, second.id);
        });
        return all;
    }

    @Transactional
    public TripEntity create(long accountId, NewTrip input, String key, String fingerprint) {
        String replay = idempotency.replay(accountId, "createTrip", key, fingerprint);
        if (replay != null) {
            return em.find(TripEntity.class, Long.parseLong(replay));
        }

        if (input.title() == null || input.title().isBlank()) {
            throw ApiException.badRequest("INVALID_TITLE", "Provide a title.", "title");
        }
        if (input.cities() == null || input.cities().isEmpty()) {
            throw ApiException.badRequest("CITIES_REQUIRED", "Provide at least one city.", "cities");
        }
        if (input.mode() == null) {
            throw ApiException.badRequest("INVALID_MODE", "Provide FIXED or FLEXIBLE.", "mode");
        }
        if (input.start() == null || input.end() == null) {
            throw ApiException.badRequest("INVALID_DATES", "Provide the start and end dates.", "start");
        }
        if (input.end().isBefore(input.start())) {
            throw ApiException.badRequest("INVALID_DATES", "The end date must not be before the start date.", "end");
        }
        for (CityInput city : input.cities()) {
            requireCityName(city);
            requireZone(city.zone(), "cities.zone");
        }

        int span = (int) (ChronoUnit.DAYS.between(input.start(), input.end()) + 1);
        int days;
        TripState state;
        if (input.mode() == TripMode.FIXED) {
            days = span;
            state = TripState.SCHEDULING;
        } else {
            Integer requested = input.days();
            if (requested == null || requested < 1 || requested > span) {
                throw ApiException.badRequest("INVALID_DAYS",
                        "Choose between 1 and " + span + " days.", "days");
            }
            days = requested;
            state = TripState.COLLECTING;
        }

        LocalDateTime now = Times.now(clock);
        TripEntity trip = new TripEntity();
        trip.creator = accountId;
        trip.organiser = accountId;
        trip.title = input.title().trim();
        trip.description = input.description();
        trip.cover = input.cover();
        trip.mode = input.mode();
        if (input.mode() == TripMode.FIXED) {
            trip.startDay = input.start();
            trip.endDay = input.end();
        } else {
            trip.windowStart = input.start();
            trip.windowEnd = input.end();
        }
        trip.days = days;
        trip.zone = input.cities().get(0).zone();
        trip.state = state;
        trip.expired = false;
        trip.suspended = false;
        trip.deleted = false;
        trip.everShared = false;
        trip.rev = 1;
        trip.planRev = 1;
        trip.rosterRev = 1;
        trip.ballotRev = 1;
        trip.reviewRev = 1;
        trip.proposalRev = 1;
        trip.availabilityRev = 1;
        trip.commentRev = 1;
        trip.createdAt = now;
        em.persist(trip);
        em.flush();

        int ordinal = 1;
        for (CityInput city : input.cities()) {
            DestinationEntity destination = new DestinationEntity();
            destination.tripId = trip.id;
            destination.ordinal = ordinal++;
            destination.name = city.name().trim();
            destination.zone = city.zone();
            em.persist(destination);
        }

        MembershipEntity membership = new MembershipEntity();
        membership.tripId = trip.id;
        membership.userId = accountId;
        membership.status = MembershipStatus.ACTIVE;
        membership.joinedAt = now;
        membership.blocked = false;
        em.persist(membership);

        idempotency.record(accountId, "createTrip", key, fingerprint, String.valueOf(trip.id));
        return trip;
    }

    public TripEntity edit(long tripId, long accountId, EditTrip input, long expectedRev) {
        return guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            requireVersion(trip, expectedRev);
            if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The trip can only be edited while collecting or scheduling.", null, null);
            }

            if (input.title() != null) {
                if (input.title().isBlank()) {
                    throw ApiException.badRequest("INVALID_TITLE", "Provide a title.", "title");
                }
                trip.title = input.title().trim();
            }
            if (input.description() != null) {
                trip.description = input.description();
            }
            if (input.cover() != null) {
                trip.cover = input.cover();
            }
            if (input.zone() != null) {
                requireZone(input.zone(), "zone");
                trip.zone = input.zone();
            }
            if (input.windowStart() != null || input.windowEnd() != null || input.days() != null) {
                if (trip.state != TripState.COLLECTING) {
                    throw ApiException.conflict("WINDOW_LOCKED",
                            "The candidate range can only change while collecting.", null, null);
                }
                LocalDate windowStart = input.windowStart() == null ? trip.windowStart : input.windowStart();
                LocalDate windowEnd = input.windowEnd() == null ? trip.windowEnd : input.windowEnd();
                if (windowStart == null || windowEnd == null || windowEnd.isBefore(windowStart)) {
                    throw ApiException.badRequest("INVALID_DATES", "Provide a valid candidate range.", "windowEnd");
                }
                int span = (int) (ChronoUnit.DAYS.between(windowStart, windowEnd) + 1);
                int days = input.days() == null ? trip.days : input.days();
                if (days < 1 || days > span) {
                    throw ApiException.badRequest("INVALID_DAYS",
                            "Choose between 1 and " + span + " days.", "days");
                }
                trip.windowStart = windowStart;
                trip.windowEnd = windowEnd;
                trip.days = days;
                trip.expired = false;
            }
            if (input.cities() != null) {
                applyCities(trip, input.cities());
            }

            trip.rev++;
            return trip;
        });
    }

    public TripEntity cancel(long tripId, long accountId, long expectedRev, boolean confirm,
                             String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            requireVersion(trip, expectedRev);
            if (!confirm) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm the cancellation.", "confirm");
            }
            if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING
                    && trip.state != TripState.PUBLISHED) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The trip cannot be cancelled in this state.", null, null);
            }
            String replay = idempotency.replay(accountId, "cancelTrip", key, fingerprint);
            if (replay != null) {
                return trip;
            }
            trip.state = TripState.CANCELLED;
            trip.rev++;
            notices.notifyMembers(trip, accountId, NoticeService.CANCEL, "/trips/" + trip.id);
            idempotency.record(accountId, "cancelTrip", key, fingerprint, String.valueOf(trip.id));
            return trip;
        });
    }

    public void delete(long tripId, long accountId, long expectedRev, boolean confirm) {
        guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            requireVersion(trip, expectedRev);
            if (!confirm) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm the deletion.", "confirm");
            }
            if (trip.everShared) {
                throw ApiException.conflict("TRIP_SHARED",
                        "A trip that other members joined can only be cancelled.", null, null);
            }
            if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The trip cannot be deleted in this state.", null, null);
            }
            trip.deleted = true;
            trip.rev++;
            return null;
        });
    }

    public Views.Impact previewShift(long tripId, LocalDate start, LocalDate end) {
        TripEntity trip = access.requireTrip(tripId);
        if (!trip.hasDates()) {
            throw ApiException.conflict("DATES_NOT_SET", "Choose the trip dates first.", null, null);
        }
        if (start == null || end == null || end.isBefore(start)) {
            throw ApiException.badRequest("INVALID_DATES", "Provide a valid range.", "end");
        }
        long delta = ChronoUnit.DAYS.between(trip.startDay, start);
        List<Long> moved = new ArrayList<>();
        List<Long> unscheduled = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (OccurrenceEntity item : itinerary.items(tripId)) {
            LocalDateTime shifted = item.startLocal.plusDays(delta);
            if (shifted.toLocalDate().isBefore(start) || shifted.toLocalDate().isAfter(end)) {
                unscheduled.add(item.id);
            } else {
                moved.add(item.id);
            }
        }
        if (!unscheduled.isEmpty()) {
            warnings.add(unscheduled.size() + " activity(ies) will return to the unscheduled list.");
        }
        Views.Impact impact = new Views.Impact();
        impact.moved = moved;
        impact.unscheduled = unscheduled;
        impact.warnings = warnings;
        impact.revision = trip.planRev;
        return impact;
    }

    public TripEntity shiftDates(long tripId, long accountId, LocalDate start, LocalDate end, boolean confirm,
                                 long expectedRev, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            requireVersion(trip, expectedRev);
            if (!trip.hasDates()) {
                throw ApiException.conflict("DATES_NOT_SET", "Choose the trip dates first.", null, null);
            }
            if (trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "Dates can only be changed while scheduling.", null, null);
            }
            if (start == null || end == null || end.isBefore(start)) {
                throw ApiException.badRequest("INVALID_DATES", "Provide a valid range.", "end");
            }
            if (!confirm) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm the date change.", "confirm");
            }
            String replay = idempotency.replay(accountId, "shiftDates", key, fingerprint);
            if (replay != null) {
                return trip;
            }

            String before = JsonText.object("start", String.valueOf(trip.startDay), "end", String.valueOf(trip.endDay));
            ItineraryService.ShiftOutcome outcome = itinerary.shift(trip, start, end);
            trip.startDay = start;
            trip.endDay = end;
            trip.days = (int) (ChronoUnit.DAYS.between(start, end) + 1);
            trip.planRev++;
            trip.reviewRev++;
            trip.rev++;

            TripChangeEntity change = new TripChangeEntity();
            change.tripId = trip.id;
            change.actor = accountId;
            change.action = "SHIFT_DATES";
            change.target = "trip:" + trip.id;
            change.source = TripChangeEntity.SOURCE_MANUAL;
            change.beforeJson = before;
            change.afterJson = JsonText.object("start", String.valueOf(start), "end", String.valueOf(end),
                    "moved", String.valueOf(outcome.moved().size()),
                    "unscheduled", String.valueOf(outcome.unscheduled().size()));
            change.planRev = trip.planRev;
            change.happenedAt = Times.now(clock);
            em.persist(change);

            notices.notifyMembers(trip, accountId, NoticeService.DATES, "/trips/" + trip.id);
            idempotency.record(accountId, "shiftDates", key, fingerprint, String.valueOf(trip.id));
            return trip;
        });
    }

    private void applyCities(TripEntity trip, List<CityInput> cities) {
        List<DestinationEntity> existing = destinations(trip.id);
        Map<Long, DestinationEntity> active = new HashMap<>();
        for (DestinationEntity destination : existing) {
            if (destination.retiredAt == null) {
                active.put(destination.id, destination);
            }
        }

        List<DestinationEntity> ordered = new ArrayList<>();
        Set<Long> kept = new HashSet<>();
        for (CityInput city : cities) {
            if (city.id() != null) {
                DestinationEntity destination = active.get(city.id());
                if (destination == null) {
                    throw ApiException.notFound("CITY_NOT_FOUND", "The city is not part of this trip.");
                }
                if (city.name() != null && !city.name().isBlank()) {
                    destination.name = city.name().trim();
                }
                if (city.zone() != null && !city.zone().isBlank()) {
                    requireZone(city.zone(), "cities.zone");
                    destination.zone = city.zone();
                }
                ordered.add(destination);
                kept.add(destination.id);
            } else {
                requireCityName(city);
                requireZone(city.zone(), "cities.zone");
                DestinationEntity destination = new DestinationEntity();
                destination.tripId = trip.id;
                destination.name = city.name().trim();
                destination.zone = city.zone();
                em.persist(destination);
                ordered.add(destination);
                kept.add(destination.id);
            }
        }

        for (DestinationEntity destination : active.values()) {
            if (kept.contains(destination.id)) {
                continue;
            }
            List<String> blocking = blockingReferences(trip.id, destination.id);
            if (!blocking.isEmpty()) {
                throw ApiException.conflict("CITY_IN_USE",
                        "The city is still referenced by proposals or scheduled items.", null, blocking);
            }
            destination.retiredAt = Times.now(clock);
            destination.ordinal = null;
        }

        if (ordered.isEmpty()) {
            throw ApiException.unprocessable("LAST_CITY", "Keep at least one city.", "cities");
        }

        int offset = 1000;
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).ordinal = offset + i;
        }
        em.flush();
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).ordinal = i + 1;
        }
        em.flush();
    }

    private List<String> blockingReferences(long tripId, long cityId) {
        List<String> blocking = new ArrayList<>();
        List<ProposalEntity> proposals = em.createQuery("select p from ProposalEntity p "
                        + "where p.tripId = :trip and p.cityId = :city and p.deleted = false",
                        ProposalEntity.class)
                .setParameter("trip", tripId)
                .setParameter("city", cityId)
                .getResultList();
        for (ProposalEntity proposal : proposals) {
            blocking.add("proposal " + proposal.id + " (" + proposal.name + ")");
        }
        List<OccurrenceEntity> items = em.createQuery("select o from OccurrenceEntity o "
                        + "where o.tripId = :trip and (o.fromCity = :city or o.toCity = :city)",
                        OccurrenceEntity.class)
                .setParameter("trip", tripId)
                .setParameter("city", cityId)
                .getResultList();
        for (OccurrenceEntity item : items) {
            blocking.add("item " + item.id);
        }
        return blocking;
    }

    private void requireOrganiser(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        if (!Objects.equals(trip.organiser, accountId)) {
            throw ApiException.forbidden("ORGANISER_REQUIRED", "Only the organiser may do this.");
        }
    }

    private void requireVersion(TripEntity trip, long expectedRev) {
        if (trip.rev != expectedRev) {
            throw ApiException.preconditionFailed("VERSION_OUTDATED",
                    "The trip changed since it was loaded.", trip.rev);
        }
    }

    private void requireCityName(CityInput city) {
        if (city == null || city.name() == null || city.name().isBlank()) {
            throw ApiException.badRequest("INVALID_CITY", "Provide a city name.", "cities.name");
        }
    }

    private void requireZone(String zone, String field) {
        if (zone == null || zone.isBlank()) {
            throw ApiException.badRequest("INVALID_ZONE", "Provide an IANA time zone.", field);
        }
        try {
            ZoneId.of(zone);
        } catch (Exception failure) {
            throw ApiException.badRequest("INVALID_ZONE", "Provide an IANA time zone.", field);
        }
    }
}
