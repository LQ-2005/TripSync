package edu.cst3492.tripsync.voting;

import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipService;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * M06 named ballots and the A2 preference score.
 *
 * <p>Every member holds one equally weighted choice per proposal and may change or withdraw it as
 * often as needed while collecting and scheduling. Publishing or cancelling locks the ballots;
 * reopening restores them with the earlier choices. Votes never move, add or remove an itinerary
 * item.
 */
@ApplicationScoped
public class VotingService {

    @PersistenceContext
    private EntityManager em;

    @Inject
    private TripWriteGuard guard;

    @Inject
    private AccessGuard access;

    @Inject
    private MembershipService members;

    @Inject
    private Clock clock;

    public Views.Votes votes(long tripId, long proposalId) {
        TripEntity trip = access.requireTrip(tripId);
        ProposalEntity proposal = requireProposal(tripId, proposalId);
        return build(trip, proposal);
    }

    public Views.Votes vote(long tripId, long accountId, long proposalId, VoteChoice choice) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireVotingOpen(trip);
            ProposalEntity proposal = requireProposal(tripId, proposalId);
            if (choice == null) {
                throw ApiException.badRequest("INVALID_CHOICE",
                        "Provide INTERESTED, NEUTRAL or AGAINST.", "choice");
            }

            List<BallotEntity> existing = em.createQuery("select b from BallotEntity b "
                            + "where b.proposalId = :proposal and b.memberId = :member", BallotEntity.class)
                    .setParameter("proposal", proposal.id)
                    .setParameter("member", membership.id)
                    .getResultList();
            if (existing.isEmpty()) {
                BallotEntity ballot = new BallotEntity();
                ballot.proposalId = proposal.id;
                ballot.memberId = membership.id;
                ballot.choice = choice;
                ballot.votedAt = Times.now(clock);
                em.persist(ballot);
            } else {
                BallotEntity ballot = existing.get(0);
                ballot.choice = choice;
                ballot.votedAt = Times.now(clock);
            }
            em.flush();

            trip.ballotRev++;
            trip.rev++;
            return build(trip, proposal);
        });
    }

    public Views.Votes withdraw(long tripId, long accountId, long proposalId) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireVotingOpen(trip);
            ProposalEntity proposal = requireProposal(tripId, proposalId);

            int removed = em.createQuery("delete from BallotEntity b "
                            + "where b.proposalId = :proposal and b.memberId = :member")
                    .setParameter("proposal", proposal.id)
                    .setParameter("member", membership.id)
                    .executeUpdate();
            if (removed > 0) {
                trip.ballotRev++;
                trip.rev++;
            }
            em.flush();
            return build(trip, proposal);
        });
    }

    private Views.Votes build(TripEntity trip, ProposalEntity proposal) {
        List<MembershipEntity> active = members.activeMembers(trip.id);
        List<BallotEntity> ballots = em.createQuery("select b from BallotEntity b "
                        + "where b.proposalId = :proposal", BallotEntity.class)
                .setParameter("proposal", proposal.id)
                .getResultList();
        Map<Long, BallotEntity> byMember = new HashMap<>();
        for (BallotEntity ballot : ballots) {
            byMember.put(ballot.memberId, ballot);
        }

        int interested = 0;
        int neutral = 0;
        int against = 0;
        Views.Votes view = new Views.Votes();
        view.ballots = new ArrayList<>();
        view.missing = new ArrayList<>();
        for (MembershipEntity member : active) {
            BallotEntity ballot = byMember.get(member.id);
            if (ballot == null) {
                view.missing.add(members.view(member, trip));
                continue;
            }
            switch (ballot.choice) {
                case INTERESTED -> interested++;
                case NEUTRAL -> neutral++;
                case AGAINST -> against++;
                default -> throw new IllegalStateException("Unexpected choice " + ballot.choice);
            }
            Views.Ballot entry = new Views.Ballot();
            entry.member = members.view(member, trip);
            entry.choice = ballot.choice.name();
            view.ballots.add(entry);
        }

        VoteScorer.Score score = VoteScorer.score(
                new VoteScorer.Tally(interested, neutral, against, active.size()));
        view.turnout = score.turnout();
        view.score = score.score();
        view.grade = score.grade().name();
        return view;
    }

    private ProposalEntity requireProposal(long tripId, long proposalId) {
        ProposalEntity proposal = em.find(ProposalEntity.class, proposalId);
        if (proposal == null || proposal.tripId == null || proposal.tripId.longValue() != tripId
                || proposal.deleted) {
            throw ApiException.notFound("PROPOSAL_NOT_FOUND", "The proposal is not part of this trip.");
        }
        return proposal;
    }

    private MembershipEntity requireMember(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }

    private void requireVotingOpen(TripEntity trip) {
        if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING) {
            throw ApiException.conflict("VOTING_CLOSED",
                    "Voting is closed in this state.", null, null);
        }
    }
}
