package edu.cst3492.tripsync.collaboration;

import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipService;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.proposal.ProposalService;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * M10 proposal comments: short flat text, author and organiser moderation, no nested threads.
 * Comments never alter votes or the itinerary.
 */
@ApplicationScoped
public class CommentService {

    private static final int MAX_LENGTH = 255;

    @PersistenceContext
    private EntityManager em;

    @Inject
    private TripWriteGuard guard;

    @Inject
    private AccessGuard access;

    @Inject
    private Idempotency idempotency;

    @Inject
    private ProposalService proposals;

    @Inject
    private MembershipService members;

    @Inject
    private Clock clock;

    public List<CollaborationViews.Comment> list(long tripId, long proposalId) {
        TripEntity trip = access.requireTrip(tripId);
        proposals.require(tripId, proposalId);
        List<CollaborationViews.Comment> views = new ArrayList<>();
        List<CommentEntity> rows = em.createQuery("select c from CommentEntity c "
                        + "where c.proposalId = :proposal and c.deleted = false order by c.createdAt, c.id",
                        CommentEntity.class)
                .setParameter("proposal", proposalId)
                .getResultList();
        for (CommentEntity row : rows) {
            views.add(view(row, trip));
        }
        return views;
    }

    public CollaborationViews.Comment add(long tripId, long accountId, long proposalId, String text,
                                          String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireWritable(trip);
            proposals.require(tripId, proposalId);
            String replay = idempotency.replay(accountId, "addComment", key, fingerprint);
            if (replay != null) {
                return view(em.find(CommentEntity.class, Long.parseLong(replay)), trip);
            }
            if (text == null || text.isBlank()) {
                throw ApiException.badRequest("COMMENT_REQUIRED", "Write a comment.", "text");
            }
            String trimmed = text.trim();
            if (trimmed.length() > MAX_LENGTH) {
                throw ApiException.badRequest("COMMENT_TOO_LONG",
                        "Use at most " + MAX_LENGTH + " characters.", "text");
            }
            CommentEntity entity = new CommentEntity();
            entity.proposalId = proposalId;
            entity.author = membership.id;
            entity.body = trimmed;
            entity.createdAt = Times.now(clock);
            entity.deleted = false;
            em.persist(entity);
            em.flush();
            trip.commentRev++;
            trip.rev++;
            idempotency.record(accountId, "addComment", key, fingerprint, String.valueOf(entity.id));
            return view(entity, trip);
        });
    }

    public void remove(long tripId, long accountId, long proposalId, long commentId) {
        guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireWritable(trip);
            proposals.require(tripId, proposalId);
            CommentEntity entity = em.find(CommentEntity.class, commentId);
            if (entity == null || entity.proposalId == null || entity.proposalId.longValue() != proposalId
                    || entity.deleted) {
                throw ApiException.notFound("COMMENT_NOT_FOUND", "The comment is not available.");
            }
            boolean author = Objects.equals(entity.author, membership.id);
            boolean organiser = Objects.equals(trip.organiser, accountId);
            if (!author && !organiser) {
                throw ApiException.forbidden("COMMENT_FORBIDDEN",
                        "Only the author or the organiser may remove a comment.");
            }
            entity.deleted = true;
            trip.commentRev++;
            trip.rev++;
            return null;
        });
    }

    private CollaborationViews.Comment view(CommentEntity entity, TripEntity trip) {
        CollaborationViews.Comment view = new CollaborationViews.Comment();
        view.id = entity.id;
        MembershipEntity author = em.find(MembershipEntity.class, entity.author);
        view.author = author == null ? null : members.view(author, trip);
        view.text = entity.body;
        view.createdAt = Times.iso(entity.createdAt);
        return view;
    }

    private MembershipEntity requireMember(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }

    private void requireWritable(TripEntity trip) {
        if (trip.state == TripState.COMPLETED || trip.state == TripState.CANCELLED) {
            throw ApiException.conflict("STATE_NOT_ALLOWED",
                    "The trip is read-only in this state.", null, null);
        }
    }
}
