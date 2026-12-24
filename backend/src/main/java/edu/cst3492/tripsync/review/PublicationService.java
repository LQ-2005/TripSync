package edu.cst3492.tripsync.review;

import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.itinerary.ItineraryService;
import edu.cst3492.tripsync.itinerary.OccurrenceEntity;
import edu.cst3492.tripsync.itinerary.ScheduleValidator;
import edu.cst3492.tripsync.itinerary.TripChangeEntity;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipService;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.JsonText;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import edu.cst3492.tripsync.voting.VotingService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * M09 review, publication and reopening.
 *
 * <p>Feedback is bound to the plan revision it was written for, so a material change to dates, times
 * or scheduled items invalidates earlier confirmations while their history stays. Publication
 * serialises every check in one transaction: versions, an empty plan, blocking schedule errors,
 * unacknowledged warnings and the trip clock.
 */
@ApplicationScoped
public class PublicationService {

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
    private VotingService voting;

    @Inject
    private MembershipService members;

    @Inject
    private NoticeService notices;

    @Inject
    private Clock clock;

    public Views.Review review(long tripId) {
        TripEntity trip = access.requireTrip(tripId);
        return buildReview(trip);
    }

    public Views.Review feedback(long tripId, long accountId, FeedbackDecision decision, String reason,
                                 long planVersion) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            if (trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "Feedback is only possible while scheduling.", null, null);
            }
            if (decision == null) {
                throw ApiException.badRequest("INVALID_DECISION",
                        "Provide CONFIRMED, CHANGES or PENDING.", "decision");
            }
            if (planVersion != trip.planRev) {
                throw ApiException.conflict("OUTDATED",
                        "The plan changed since it was reviewed.", trip.planRev, null);
            }
            if (decision == FeedbackDecision.CHANGES && (reason == null || reason.isBlank())) {
                throw ApiException.badRequest("REASON_REQUIRED",
                        "Describe the requested changes.", "reason");
            }

            FeedbackEntity entity = new FeedbackEntity();
            entity.memberId = membership.id;
            entity.planRev = trip.planRev;
            entity.decision = decision;
            entity.message = reason;
            entity.writtenAt = Times.now(clock);
            em.persist(entity);
            em.flush();

            trip.reviewRev++;
            trip.rev++;
            if (decision == FeedbackDecision.CHANGES) {
                notices.notifyUser(trip.organiser, trip.id, NoticeService.CHANGES,
                        "/trips/" + trip.id + "#review");
            }
            return buildReview(trip);
        });
    }

    public TripEntity publish(long tripId, long accountId, long planVersion, long reviewVersion,
                              List<String> acknowledge, boolean confirm, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireOrganiser(trip, accountId);
            if (!confirm) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm the publication.", "confirm");
            }
            if (trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "Only a trip in scheduling can be published.", null, null);
            }
            if (!trip.hasDates()) {
                throw ApiException.conflict("DATES_NOT_SET", "Choose the trip dates first.", null, null);
            }

            String replay = idempotency.replay(accountId, "publish", key, fingerprint);
            if (replay != null) {
                return trip;
            }
            if (planVersion != trip.planRev) {
                throw ApiException.conflict("OUTDATED",
                        "The plan changed; refresh the review before publishing.", trip.planRev, null);
            }
            if (reviewVersion != trip.reviewRev) {
                throw ApiException.conflict("OUTDATED",
                        "The feedback changed; refresh the review before publishing.", trip.reviewRev, null);
            }
            if (itinerary.items(trip.id).isEmpty()) {
                throw ApiException.conflict("EMPTY_PLAN",
                        "Add at least one activity before publishing.", null, null);
            }

            LocalDate today = Times.today(clock, trip.zone);
            if (today.isAfter(trip.endDay)) {
                throw ApiException.conflict("TRIP_EXPIRED",
                        "The selected dates have already passed.", null, null);
            }

            List<MembershipEntity> active = members.activeMembers(trip.id);
            Map<Long, FeedbackEntity> latest = latestFeedback(trip, active);
            List<Views.Warning> warnings = warnings(trip, active, latest);

            List<String> errors = warnings.stream()
                    .filter(warning -> ScheduleValidator.LEVEL_ERROR.equals(warning.level))
                    .map(warning -> warning.message)
                    .toList();
            if (!errors.isEmpty()) {
                throw ApiException.conflict("SCHEDULE_CONFLICT",
                        "The plan still has blocking conflicts.", null, errors);
            }

            List<String> acknowledged = acknowledge == null ? List.of() : acknowledge;
            List<String> missing = warnings.stream()
                    .filter(warning -> ScheduleValidator.LEVEL_WARNING.equals(warning.level))
                    .map(warning -> warning.id)
                    .filter(id -> !acknowledged.contains(id))
                    .toList();
            if (!missing.isEmpty()) {
                throw ApiException.conflict("ACK_REQUIRED",
                        "Acknowledge the current warnings before publishing.", null, missing);
            }

            PublicationEntity publication = new PublicationEntity();
            publication.tripId = trip.id;
            publication.planRev = trip.planRev;
            publication.actor = membership.id;
            publication.warnings = JsonText.array(
                    warnings.stream().map(warning -> warning.id).toArray(String[]::new));
            publication.publishedAt = Times.now(clock);
            em.persist(publication);

            String before = JsonText.object("state", trip.state.name());
            trip.state = today.isBefore(trip.startDay) ? TripState.PUBLISHED : TripState.ONGOING;
            trip.expired = false;
            trip.planRev++;
            trip.reviewRev++;
            trip.rev++;
            record(trip, accountId, "PUBLISH", before,
                    JsonText.object("state", trip.state.name(),
                            "planRev", String.valueOf(publication.planRev)));
            notices.notifyMembers(trip, accountId, NoticeService.PUBLISH, "/trips/" + trip.id);
            idempotency.record(accountId, "publish", key, fingerprint, String.valueOf(trip.id));
            return trip;
        });
    }

    public TripEntity reopen(long tripId, long accountId, long expectedRev, boolean confirm,
                             String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireMember(trip, accountId);
            requireOrganiser(trip, accountId);
            if (!confirm) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm the reopening.", "confirm");
            }
            if (trip.rev != expectedRev) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The trip changed since it was loaded.", trip.rev);
            }
            if (trip.state != TripState.PUBLISHED) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "Only a published trip can be reopened.", null, null);
            }
            LocalDate today = Times.today(clock, trip.zone);
            if (trip.hasDates() && !today.isBefore(trip.startDay)) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The trip has already started and cannot be reopened.", null, null);
            }

            String replay = idempotency.replay(accountId, "reopen", key, fingerprint);
            if (replay != null) {
                return trip;
            }

            String before = JsonText.object("state", trip.state.name());
            trip.state = TripState.SCHEDULING;
            trip.planRev++;
            trip.reviewRev++;
            trip.rev++;
            record(trip, accountId, "REOPEN", before, JsonText.object("state", trip.state.name()));
            notices.notifyMembers(trip, accountId, NoticeService.REOPEN, "/trips/" + trip.id);
            idempotency.record(accountId, "reopen", key, fingerprint, String.valueOf(trip.id));
            return trip;
        });
    }

    private Views.Review buildReview(TripEntity trip) {
        List<MembershipEntity> active = members.activeMembers(trip.id);
        Map<Long, FeedbackEntity> latest = latestFeedback(trip, active);

        Views.Review view = new Views.Review();
        view.planVersion = trip.planRev;
        view.reviewVersion = trip.reviewRev;
        view.feedback = new ArrayList<>();
        view.pending = new ArrayList<>();
        for (MembershipEntity member : active) {
            FeedbackEntity row = latest.get(member.id);
            if (row == null || row.decision == FeedbackDecision.PENDING) {
                view.pending.add(members.view(member, trip));
                continue;
            }
            Views.Opinion opinion = new Views.Opinion();
            opinion.member = members.view(member, trip);
            Views.Feedback feedback = new Views.Feedback();
            feedback.decision = row.decision.name();
            feedback.reason = row.message;
            feedback.planVersion = row.planRev;
            opinion.feedback = feedback;
            view.feedback.add(opinion);
        }
        view.warnings = warnings(trip, active, latest);
        return view;
    }

    /** Latest opinion of every member for the current plan revision. */
    private Map<Long, FeedbackEntity> latestFeedback(TripEntity trip, List<MembershipEntity> active) {
        Map<Long, FeedbackEntity> latest = new HashMap<>();
        if (active.isEmpty()) {
            return latest;
        }
        List<Long> ids = new ArrayList<>();
        for (MembershipEntity member : active) {
            ids.add(member.id);
        }
        List<FeedbackEntity> rows = em.createQuery("select f from FeedbackEntity f "
                        + "where f.planRev = :plan and f.memberId in :members order by f.writtenAt, f.id",
                        FeedbackEntity.class)
                .setParameter("plan", trip.planRev)
                .setParameter("members", ids)
                .getResultList();
        for (FeedbackEntity row : rows) {
            latest.put(row.memberId, row);
        }
        return latest;
    }

    /** BR-21 schedule warnings, BR-18 ballot warnings and open change requests. */
    private List<Views.Warning> warnings(TripEntity trip, List<MembershipEntity> active,
                                         Map<Long, FeedbackEntity> latest) {
        List<Views.Warning> warnings = new ArrayList<>();
        for (ScheduleValidator.Warning warning : itinerary.currentWarnings(trip.id)) {
            warnings.add(Views.warning(warning));
        }
        for (ScheduleValidator.Warning suggestion : itinerary.currentSuggestions(trip.id)) {
            warnings.add(Views.warning(suggestion));
        }

        Set<Long> scheduled = new LinkedHashSet<>();
        for (OccurrenceEntity item : itinerary.items(trip.id)) {
            scheduled.add(item.proposalId);
        }
        for (Long proposalId : scheduled) {
            Views.Votes votes = voting.votes(trip.id, proposalId);
            String name = proposalName(proposalId);
            if (votes.ballots.isEmpty()) {
                warnings.add(warning("NO_VOTES-" + proposalId,
                        "The scheduled activity \"" + name + "\" has no votes."));
                continue;
            }
            if (votes.turnout < 0.5) {
                warnings.add(warning("LOW_TURNOUT-" + proposalId,
                        "Fewer than half of the members voted on \"" + name + "\"."));
            }
            if (votes.score != null && votes.score < 40) {
                warnings.add(warning("LOW_SCORE-" + proposalId,
                        "The preference score of \"" + name + "\" is below 40."));
            }
        }

        for (MembershipEntity member : active) {
            FeedbackEntity row = latest.get(member.id);
            if (row != null && row.decision == FeedbackDecision.CHANGES) {
                warnings.add(warning("CHANGES-" + member.id,
                        members.view(member, trip).name + " requested changes: " + row.message));
            }
        }
        return warnings;
    }

    private Views.Warning warning(String id, String message) {
        Views.Warning warning = new Views.Warning();
        warning.id = id;
        warning.level = ScheduleValidator.LEVEL_WARNING;
        warning.message = message;
        warning.itemIds = List.of();
        return warning;
    }

    private String proposalName(long proposalId) {
        ProposalEntity proposal = em.find(ProposalEntity.class, proposalId);
        return proposal == null ? "activity " + proposalId : proposal.name;
    }

    private MembershipEntity requireMember(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }

    private void requireOrganiser(TripEntity trip, long accountId) {
        if (!Objects.equals(trip.organiser, accountId)) {
            throw ApiException.forbidden("ORGANISER_REQUIRED", "Only the organiser may do this.");
        }
    }

    private void record(TripEntity trip, long accountId, String action, String before, String after) {
        TripChangeEntity change = new TripChangeEntity();
        change.tripId = trip.id;
        change.actor = accountId;
        change.action = action;
        change.target = "trip:" + trip.id;
        change.source = TripChangeEntity.SOURCE_MANUAL;
        change.beforeJson = before;
        change.afterJson = after;
        change.planRev = trip.planRev;
        change.happenedAt = Times.now(clock);
        em.persist(change);
    }
}
