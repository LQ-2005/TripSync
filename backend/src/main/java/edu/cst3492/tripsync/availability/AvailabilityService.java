package edu.cst3492.tripsync.availability;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipStatus;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * M04 date negotiation: per day replies, A1 continuous window ranking and the organiser's decision.
 *
 * <p>Unsubmitted members never take part in the score. Choosing dates is possible before everyone
 * replied, but then requires a second confirmation, and a window that every replied member cannot
 * attend can never be selected.
 */
@ApplicationScoped
public class AvailabilityService {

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

    public Views.Matches submit(long tripId, long accountId, List<Views.Answer> days) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = access.findActiveMembership(tripId, accountId);
            if (membership == null) {
                throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
            }
            if (trip.state != TripState.COLLECTING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "Availability can only be submitted while collecting.", null, null);
            }
            if (trip.expired) {
                throw ApiException.conflict("WINDOW_EXPIRED",
                        "The candidate range has expired; the organiser must update it.", null, null);
            }
            if (days == null || days.isEmpty()) {
                throw ApiException.badRequest("INVALID_REPLY", "Provide at least one day.", "days");
            }

            em.createQuery("delete from AvailabilityEntity a where a.memberId = :member")
                    .setParameter("member", membership.id)
                    .executeUpdate();

            for (Views.Answer answer : days) {
                LocalDate day = parseDay(answer == null ? null : answer.day);
                AnswerStatus status = parseStatus(answer == null ? null : answer.status);
                if (trip.windowStart != null && (day.isBefore(trip.windowStart) || day.isAfter(trip.windowEnd))) {
                    throw ApiException.badRequest("DAY_OUT_OF_RANGE",
                            "The day is outside the candidate range.", "days");
                }
                AvailabilityEntity entity = new AvailabilityEntity();
                entity.memberId = membership.id;
                entity.day = day;
                entity.answer = status;
                entity.submittedAt = Times.now(clock);
                em.persist(entity);
            }
            em.flush();

            trip.availabilityRev++;
            trip.rev++;
            return matches(trip);
        });
    }

    public Views.Reply own(long tripId, long accountId) {
        MembershipEntity membership = access.findActiveMembership(tripId, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        List<AvailabilityEntity> rows = em.createQuery("select a from AvailabilityEntity a "
                        + "where a.memberId = :member order by a.day", AvailabilityEntity.class)
                .setParameter("member", membership.id)
                .getResultList();
        Views.Reply reply = new Views.Reply();
        reply.days = new ArrayList<>();
        for (AvailabilityEntity row : rows) {
            Views.Answer answer = new Views.Answer();
            answer.day = row.day.toString();
            answer.status = row.answer.name();
            reply.days.add(answer);
        }
        return reply;
    }

    public Views.Matches matches(long tripId) {
        return matches(access.requireTrip(tripId));
    }

    public TripEntity chooseDates(long tripId, long accountId, LocalDate start, LocalDate end, boolean confirm,
                                  long expectedRevision, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = access.findActiveMembership(tripId, accountId);
            if (membership == null) {
                throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
            }
            if (!Objects.equals(trip.organiser, accountId)) {
                throw ApiException.forbidden("ORGANISER_REQUIRED", "Only the organiser may choose the dates.");
            }
            if (trip.state != TripState.COLLECTING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The dates are already decided.", null, null);
            }
            if (trip.availabilityRev != expectedRevision) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The replies changed since the matches were loaded.", trip.availabilityRev);
            }
            if (start == null || end == null) {
                throw ApiException.badRequest("INVALID_DATES", "Provide the chosen range.", "start");
            }
            if (!end.equals(start.plusDays(trip.days - 1L))) {
                throw ApiException.unprocessable("INVALID_RANGE",
                        "The range must be exactly " + trip.days + " days long.", "end");
            }
            if (trip.windowStart != null && (start.isBefore(trip.windowStart) || end.isAfter(trip.windowEnd))) {
                throw ApiException.unprocessable("INVALID_RANGE",
                        "The range is outside the candidate window.", "start");
            }

            String replay = idempotency.replay(accountId, "chooseDates", key, fingerprint);
            if (replay != null) {
                return trip;
            }

            Views.Matches matches = matches(trip);
            if (matches.windows.isEmpty()) {
                throw ApiException.conflict("NO_REPLIES",
                        "No member has replied yet, so no range can be recommended.", null, null);
            }
            Views.Window chosen = null;
            for (Views.Window window : matches.windows) {
                if (window.start.equals(start.toString())) {
                    chosen = window;
                    break;
                }
            }
            if (chosen == null) {
                throw ApiException.unprocessable("INVALID_RANGE",
                        "The range is not part of the candidate window.", "start");
            }
            if ("UNAVAILABLE".equals(chosen.grade)) {
                throw ApiException.conflict("WINDOW_UNAVAILABLE",
                        "No replied member can attend this range.", null, null);
            }
            boolean needsConfirmation = matches.provisional || "PARTIAL".equals(chosen.grade);
            if (needsConfirmation && !confirm) {
                String message = matches.provisional
                        ? "Some members have not replied yet; confirm to decide anyway."
                        : "Some members cannot attend this range; confirm to decide anyway.";
                throw ApiException.conflict("CONFIRM_REQUIRED", message, null, null);
            }

            trip.startDay = start;
            trip.endDay = end;
            trip.state = TripState.SCHEDULING;
            trip.expired = false;
            trip.planRev++;
            trip.reviewRev++;
            trip.rev++;
            notices.notifyMembers(trip, accountId, NoticeService.DATES, "/trips/" + trip.id);
            idempotency.record(accountId, "chooseDates", key, fingerprint, String.valueOf(trip.id));
            return trip;
        });
    }

    private Views.Matches matches(TripEntity trip) {
        List<MembershipEntity> members = em.createQuery("select m from MembershipEntity m "
                        + "where m.tripId = :trip and m.status = :status order by m.joinedAt",
                        MembershipEntity.class)
                .setParameter("trip", trip.id)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getResultList();

        List<Long> memberIds = new ArrayList<>();
        for (MembershipEntity member : members) {
            memberIds.add(member.id);
        }

        Map<Long, Map<LocalDate, AnswerStatus>> replies = new LinkedHashMap<>();
        if (!memberIds.isEmpty()) {
            List<AvailabilityEntity> rows = em.createQuery("select a from AvailabilityEntity a "
                            + "where a.memberId in :members", AvailabilityEntity.class)
                    .setParameter("members", memberIds)
                    .getResultList();
            for (AvailabilityEntity row : rows) {
                replies.computeIfAbsent(row.memberId, key -> new HashMap<>()).put(row.day, row.answer);
            }
        }

        List<LocalDate> candidateDays = candidateDays(trip);
        DateMatcher.Result result = candidateDays.isEmpty()
                ? new DateMatcher.Result(List.of(), members.size() > replies.size(), null, null, true)
                : DateMatcher.match(candidateDays, trip.days, replies, members.size());

        Views.Matches matches = new Views.Matches();
        matches.windows = new ArrayList<>();
        for (DateMatcher.Window window : result.windows()) {
            matches.windows.add(windowView(window));
        }

        matches.pending = new ArrayList<>();
        for (MembershipEntity member : members) {
            if (!replies.containsKey(member.id)) {
                Views.Member view = new Views.Member();
                view.id = member.id;
                AccountEntity account = em.find(AccountEntity.class, member.userId);
                view.name = account == null ? "unknown" : account.displayName;
                view.role = Objects.equals(trip.organiser, member.userId) ? "ORGANISER" : "MEMBER";
                view.blocked = member.blocked;
                matches.pending.add(view);
            }
        }
        matches.provisional = result.provisional();
        matches.shorterDays = result.shorterDays();
        matches.shorterWindow = result.shorterWindow() == null ? null : windowView(result.shorterWindow());
        matches.expand = result.expand();
        matches.revision = trip.availabilityRev;
        return matches;
    }

    private static Views.Window windowView(DateMatcher.Window window) {
        Views.Window view = new Views.Window();
        view.start = window.start().toString();
        view.end = window.end().toString();
        view.available = window.available();
        view.maybe = window.maybe();
        view.unavailable = window.unavailable();
        view.score = window.score();
        view.grade = window.grade().name();
        view.reasons = window.reasons();
        view.coordinationDays = new ArrayList<>();
        for (LocalDate day : window.coordinationDays()) {
            view.coordinationDays.add(day.toString());
        }
        return view;
    }

    private List<LocalDate> candidateDays(TripEntity trip) {
        LocalDate from = trip.windowStart != null ? trip.windowStart : trip.startDay;
        LocalDate to = trip.windowEnd != null ? trip.windowEnd : trip.endDay;
        if (from == null || to == null || to.isBefore(from)) {
            return List.of();
        }
        List<LocalDate> days = new ArrayList<>();
        long span = ChronoUnit.DAYS.between(from, to);
        for (long i = 0; i <= span; i++) {
            days.add(from.plusDays(i));
        }
        return days;
    }

    private LocalDate parseDay(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("INVALID_DAY", "Provide a day as YYYY-MM-DD.", "days");
        }
        try {
            return LocalDate.parse(raw);
        } catch (Exception failure) {
            throw ApiException.badRequest("INVALID_DAY", "Provide a day as YYYY-MM-DD.", "days");
        }
    }

    private AnswerStatus parseStatus(String raw) {
        if (raw == null) {
            throw ApiException.badRequest("INVALID_STATUS", "Provide AVAILABLE, MAYBE or UNAVAILABLE.", "days");
        }
        try {
            return AnswerStatus.valueOf(raw);
        } catch (IllegalArgumentException failure) {
            throw ApiException.badRequest("INVALID_STATUS", "Provide AVAILABLE, MAYBE or UNAVAILABLE.", "days");
        }
    }
}
