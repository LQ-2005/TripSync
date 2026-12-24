package edu.cst3492.tripsync.shared;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipStatus;
import edu.cst3492.tripsync.trip.TripEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Objects;

/**
 * Server side access checks. Every protected operation verifies account status, trip restriction,
 * current membership, role and resource ownership; roles never leak across trips.
 */
@ApplicationScoped
public class AccessGuard {

    @PersistenceContext
    private EntityManager em;

    @Inject
    private RequestContext context;

    public AccountEntity requireAccount() {
        if (!context.isAuthenticated()) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Sign in to continue.");
        }
        AccountEntity account = em.find(AccountEntity.class, context.accountId());
        if (account == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Sign in to continue.");
        }
        if (account.disabled) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "The account is disabled.");
        }
        return account;
    }

    public TripEntity requireTrip(long tripId) {
        TripEntity trip = em.find(TripEntity.class, tripId);
        if (trip == null || trip.deleted) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return trip;
    }

    /** Members only. Non members get 404 so that trip existence is not disclosed. */
    public MembershipEntity requireMember(long tripId) {
        AccountEntity account = requireAccount();
        TripEntity trip = requireTrip(tripId);
        if (trip.suspended) {
            throw ApiException.forbidden("TRIP_SUSPENDED", "The trip is suspended.");
        }
        MembershipEntity membership = findActiveMembership(tripId, account.id);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }

    public MembershipEntity requireOrganiser(long tripId) {
        MembershipEntity membership = requireMember(tripId);
        TripEntity trip = requireTrip(tripId);
        if (!Objects.equals(trip.organiser, membership.userId)) {
            throw ApiException.forbidden("ORGANISER_REQUIRED", "Only the organiser may do this.");
        }
        return membership;
    }

    public MembershipEntity findActiveMembership(long tripId, long userId) {
        List<MembershipEntity> found = em.createQuery(
                        "select m from MembershipEntity m "
                                + "where m.tripId = :trip and m.userId = :user and m.status = :status",
                        MembershipEntity.class)
                .setParameter("trip", tripId)
                .setParameter("user", userId)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }
}
