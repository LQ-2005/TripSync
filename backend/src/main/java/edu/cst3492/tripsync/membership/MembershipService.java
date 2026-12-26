package edu.cst3492.tripsync.membership;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.availability.AvailabilityEntity;
import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import edu.cst3492.tripsync.voting.BallotEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * M03 membership: invitations, joining, leaving, removal, re-entry restrictions and the transfer of
 * the single organiser role.
 *
 * <p>Leaving and removal revoke access, drop the member's availability answers and ballots and keep
 * proposals, scheduled items and history. A removed member stays blocked until the organiser lifts
 * the restriction; resetting the invitation never bypasses it.
 */
@ApplicationScoped
public class MembershipService {

    public record Invite(String code, String link) {
    }

    public record InvitationView(String title, String start, String end, boolean selected) {
    }

    /** Organiser-facing account candidate for direct invitation; the email is masked. */
    public record Suggestion(long id, String name, String email) {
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

    @Inject
    @ConfigProperty(name = "tripsync.public.url", defaultValue = "http://localhost:5173")
    String publicUrl;

    private final SecureRandom random = new SecureRandom();

    public Invite rotateInvite(long tripId, long accountId, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            if (idempotency.replay(accountId, "rotateInvite", key, fingerprint) != null) {
                throw ApiException.conflict("INVITATION_ALREADY_ROTATED",
                        "This key already rotated the invitation; use a new key to rotate again.", null, null);
            }

            em.createQuery("delete from InvitationEntity i where i.tripId = :trip")
                    .setParameter("trip", tripId)
                    .executeUpdate();

            String code = newToken();
            InvitationEntity invitation = new InvitationEntity();
            invitation.tripId = tripId;
            invitation.digest = digest(code);
            invitation.issuedAt = Times.now(clock);
            em.persist(invitation);
            em.flush();

            trip.rosterRev++;
            trip.rev++;
            idempotency.record(accountId, "rotateInvite", key, fingerprint, "invitation:" + tripId);
            return new Invite(code, publicUrl + "/invite?token=" + code);
        });
    }

    /**
     * Searches accounts the organiser may invite directly, like a user picker. Only the organiser
     * sees this list; active members of the trip and the organiser are excluded and emails are
     * masked so the lookup cannot be used to harvest addresses. A blank query returns nothing. A
     * single-character query matches only a complete display name; two or more characters keep the
     * previous display-name or email substring search.
     */
    public List<Suggestion> suggestAccounts(long tripId, long accountId, String query) {
        TripEntity trip = em.find(TripEntity.class, tripId);
        if (trip == null || trip.deleted) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        requireOrganiser(trip, accountId);
        String term = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (term.isEmpty()) {
            return List.of();
        }
        boolean exactName = term.length() == 1;
        Set<Long> activeUsers = new HashSet<>();
        List<MembershipEntity> memberships = em.createQuery("select m from MembershipEntity m "
                        + "where m.tripId = :trip and m.status = :status", MembershipEntity.class)
                .setParameter("trip", tripId)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getResultList();
        for (MembershipEntity membership : memberships) {
            if (membership.userId != null) {
                activeUsers.add(membership.userId);
            }
        }
        String jpql = exactName
                ? "select a from AccountEntity a where a.disabled = false and lower(a.displayName) = :q "
                        + "order by a.displayName, a.id"
                : "select a from AccountEntity a where a.disabled = false "
                        + "and (lower(a.displayName) like :q or lower(a.email) like :q) "
                        + "order by a.displayName, a.id";
        String pattern = exactName ? term : "%" + term + "%";
        List<AccountEntity> accounts = em.createQuery(jpql, AccountEntity.class)
                .setParameter("q", pattern)
                .setMaxResults(40)
                .getResultList();
        List<Suggestion> found = new ArrayList<>();
        for (AccountEntity account : accounts) {
            if (account.id == null || activeUsers.contains(account.id)) {
                continue;
            }
            found.add(new Suggestion(account.id, account.displayName, maskEmail(account.email)));
            if (found.size() >= 8) {
                break;
            }
        }
        return found;
    }

    /**
     * Directly adds an existing account to the trip as a member and notifies them, mirroring the
     * invitation link. The same rules apply as for joining: only collecting or scheduling trips
     * accept new members, a restricted account stays excluded until the organiser lifts it, and
     * one account holds at most one membership row per trip.
     */
    public Views.Member inviteDirect(long tripId, long accountId, long targetAccountId,
                                     String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The trip is no longer open for new members.", null, null);
            }
            String replay = idempotency.replay(accountId, "inviteDirect", key, fingerprint);
            if (replay != null && replay.startsWith("member:")) {
                MembershipEntity existing = em.find(MembershipEntity.class, Long.parseLong(replay.substring(7)));
                if (existing != null) {
                    return view(existing, trip);
                }
            }
            if (targetAccountId == accountId) {
                throw ApiException.conflict("INVITE_SELF", "You are already the organiser of this trip.", null, null);
            }
            AccountEntity target = em.find(AccountEntity.class, targetAccountId);
            if (target == null || target.disabled) {
                throw ApiException.notFound("ACCOUNT_NOT_FOUND", "The account is not available.");
            }
            List<MembershipEntity> existing = em.createQuery("select m from MembershipEntity m "
                            + "where m.tripId = :trip and m.userId = :user", MembershipEntity.class)
                    .setParameter("trip", tripId)
                    .setParameter("user", targetAccountId)
                    .getResultList();
            LocalDateTime now = Times.now(clock);
            MembershipEntity membership;
            if (!existing.isEmpty()) {
                membership = existing.get(0);
                if (membership.status == MembershipStatus.ACTIVE) {
                    throw ApiException.conflict("ALREADY_MEMBER", "The account is already a member of this trip.",
                            null, null);
                }
                if (membership.blocked) {
                    throw ApiException.forbidden("MEMBER_BLOCKED",
                            "The account was removed and is still restricted; lift the restriction first.");
                }
                membership.status = MembershipStatus.ACTIVE;
                membership.joinedAt = now;
                membership.leftAt = null;
            } else {
                membership = new MembershipEntity();
                membership.tripId = tripId;
                membership.userId = targetAccountId;
                membership.status = MembershipStatus.ACTIVE;
                membership.joinedAt = now;
                membership.blocked = false;
                em.persist(membership);
            }
            em.flush();
            trip.everShared = true;
            trip.rosterRev++;
            trip.rev++;
            notices.notifyUser(targetAccountId, tripId, NoticeService.INVITE, "/trips/" + tripId);
            idempotency.record(accountId, "inviteDirect", key, fingerprint, "member:" + membership.id);
            return view(membership, trip);
        });
    }

    private String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "";
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = email.substring(0, at);
        return local.charAt(0) + "***" + email.substring(at);
    }

    public InvitationView resolve(String token) {
        InvitationEntity invitation = findByToken(token);
        TripEntity trip = em.find(TripEntity.class, invitation.tripId);
        if (trip == null || trip.deleted || trip.suspended) {
            throw ApiException.notFound("INVITATION_INVALID", "The invitation is not valid.");
        }
        return new InvitationView(trip.title,
                String.valueOf(trip.hasDates() ? trip.startDay : trip.windowStart),
                String.valueOf(trip.hasDates() ? trip.endDay : trip.windowEnd),
                trip.hasDates());
    }

    public TripEntity join(long accountId, String token, boolean confirm, boolean acceptDates,
                           String key, String fingerprint) {
        if (!confirm) {
            throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm joining the trip.", "confirm");
        }
        InvitationEntity invitation = findByToken(token);
        long tripId = invitation.tripId;

        return guard.inTrip(tripId, trip -> {
            String replay = idempotency.replay(accountId, "join", key, fingerprint);
            if (replay != null) {
                return trip;
            }
            if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "The trip is no longer open for joining.", null, null);
            }
            if (trip.hasDates() && !acceptDates) {
                throw ApiException.conflict("DATES_ACCEPTANCE_REQUIRED",
                        "Accept the current dates to join.", null, null);
            }

            List<MembershipEntity> existing = em.createQuery("select m from MembershipEntity m "
                            + "where m.tripId = :trip and m.userId = :user", MembershipEntity.class)
                    .setParameter("trip", tripId)
                    .setParameter("user", accountId)
                    .getResultList();

            LocalDateTime now = Times.now(clock);
            if (!existing.isEmpty()) {
                MembershipEntity membership = existing.get(0);
                if (membership.status == MembershipStatus.ACTIVE) {
                    throw ApiException.conflict("ALREADY_MEMBER", "You already joined this trip.", null, null);
                }
                if (membership.blocked) {
                    throw ApiException.forbidden("MEMBER_BLOCKED",
                            "The organiser must lift the restriction before you can rejoin.");
                }
                membership.status = MembershipStatus.ACTIVE;
                membership.joinedAt = now;
                membership.leftAt = null;
            } else {
                MembershipEntity membership = new MembershipEntity();
                membership.tripId = tripId;
                membership.userId = accountId;
                membership.status = MembershipStatus.ACTIVE;
                membership.joinedAt = now;
                membership.blocked = false;
                em.persist(membership);
            }

            trip.everShared = true;
            trip.rosterRev++;
            trip.rev++;
            if (!Objects.equals(trip.organiser, accountId)) {
                notices.notifyUser(trip.organiser, tripId, NoticeService.JOIN, "/trips/" + tripId);
            }
            idempotency.record(accountId, "join", key, fingerprint, String.valueOf(tripId));
            return trip;
        });
    }

    public List<Views.Member> roster(long tripId) {
        TripEntity trip = em.find(TripEntity.class, tripId);
        List<Views.Member> views = new ArrayList<>();
        for (MembershipEntity membership : activeMembers(tripId)) {
            views.add(view(membership, trip));
        }
        return views;
    }

    /** Members whose re-entry restriction is still active, for the organiser's roster. */
    public List<Views.Member> blockedMembers(long tripId) {
        TripEntity trip = em.find(TripEntity.class, tripId);
        List<Views.Member> views = new ArrayList<>();
        List<MembershipEntity> rows = em.createQuery("select m from MembershipEntity m "
                        + "where m.tripId = :trip and m.blocked = true order by m.leftAt, m.id",
                        MembershipEntity.class)
                .setParameter("trip", tripId)
                .getResultList();
        for (MembershipEntity row : rows) {
            views.add(view(row, trip));
        }
        return views;
    }

    /** Current members in join order. Used by voting, review and the roster. */
    public List<MembershipEntity> activeMembers(long tripId) {
        return em.createQuery("select m from MembershipEntity m "
                        + "where m.tripId = :trip and m.status = :status order by m.joinedAt",
                        MembershipEntity.class)
                .setParameter("trip", tripId)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getResultList();
    }

    /** Member view with the display name and the role derived from the organiser of the trip. */
    public Views.Member view(MembershipEntity membership, TripEntity trip) {
        Views.Member view = new Views.Member();
        view.id = membership.id;
        AccountEntity account = em.find(AccountEntity.class, membership.userId);
        view.name = account == null ? "unknown" : account.displayName;
        view.role = trip != null && Objects.equals(trip.organiser, membership.userId) ? "ORGANISER" : "MEMBER";
        view.blocked = membership.blocked;
        return view;
    }

    public void leave(long tripId, long accountId) {
        guard.inTrip(tripId, trip -> {
            MembershipEntity membership = access.findActiveMembership(tripId, accountId);
            if (membership == null) {
                throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
            }
            if (Objects.equals(trip.organiser, accountId)) {
                throw ApiException.conflict("ORGANISER_MUST_TRANSFER",
                        "Transfer the organiser role before leaving.", null, null);
            }
            revoke(membership, MembershipStatus.LEFT, false);
            trip.rosterRev++;
            trip.availabilityRev++;
            trip.ballotRev++;
            trip.rev++;
            return null;
        });
    }

    public void removeMember(long tripId, long accountId, long memberId, long expectedRosterRev) {
        guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            if (trip.rosterRev != expectedRosterRev) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The member list changed since it was loaded.", trip.rosterRev);
            }
            MembershipEntity target = em.find(MembershipEntity.class, memberId);
            if (target == null || target.tripId == null || target.tripId.longValue() != tripId
                    || target.status != MembershipStatus.ACTIVE) {
                throw ApiException.notFound("MEMBER_NOT_FOUND", "The member is not part of this trip.");
            }
            if (Objects.equals(target.userId, trip.organiser)) {
                throw ApiException.conflict("CANNOT_REMOVE_ORGANISER",
                        "The organiser cannot be removed; transfer the role first.", null, null);
            }
            revoke(target, MembershipStatus.REMOVED, true);
            trip.rosterRev++;
            trip.availabilityRev++;
            trip.ballotRev++;
            trip.rev++;
            return null;
        });
    }

    public void unblock(long tripId, long accountId, long memberId) {
        guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            MembershipEntity target = em.find(MembershipEntity.class, memberId);
            if (target == null || target.tripId == null || target.tripId.longValue() != tripId) {
                throw ApiException.notFound("MEMBER_NOT_FOUND", "The member is not part of this trip.");
            }
            target.blocked = false;
            trip.rosterRev++;
            trip.rev++;
            return null;
        });
    }

    public TripEntity transfer(long tripId, long accountId, long memberId, boolean confirm,
                               long expectedRev, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            requireOrganiser(trip, accountId);
            if (trip.rev != expectedRev) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The trip changed since it was loaded.", trip.rev);
            }
            if (!confirm) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm the transfer.", "confirm");
            }
            MembershipEntity target = em.find(MembershipEntity.class, memberId);
            if (target == null || target.tripId == null || target.tripId.longValue() != tripId
                    || target.status != MembershipStatus.ACTIVE) {
                throw ApiException.notFound("MEMBER_NOT_FOUND", "The member is not part of this trip.");
            }
            if (Objects.equals(target.userId, accountId)) {
                throw ApiException.conflict("TRANSFER_TO_SELF", "Choose another member.", null, null);
            }
            String replay = idempotency.replay(accountId, "transfer", key, fingerprint);
            if (replay != null) {
                return trip;
            }
            trip.organiser = target.userId;
            trip.rosterRev++;
            trip.rev++;
            notices.notifyUser(target.userId, tripId, NoticeService.TRANSFER, "/trips/" + tripId);
            idempotency.record(accountId, "transfer", key, fingerprint, String.valueOf(tripId));
            return trip;
        });
    }

    private void revoke(MembershipEntity membership, MembershipStatus status, boolean blocked) {
        membership.status = status;
        membership.leftAt = Times.now(clock);
        membership.blocked = blocked;
        em.createQuery("delete from AvailabilityEntity a where a.memberId = :member")
                .setParameter("member", membership.id)
                .executeUpdate();
        em.createQuery("delete from BallotEntity b where b.memberId = :member")
                .setParameter("member", membership.id)
                .executeUpdate();
        em.flush();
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

    private InvitationEntity findByToken(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.badRequest("TOKEN_REQUIRED", "Provide the invitation token.", "token");
        }
        List<InvitationEntity> found = em.createQuery("select i from InvitationEntity i where i.digest = :digest",
                        InvitationEntity.class)
                .setParameter("digest", digest(token.trim()))
                .getResultList();
        if (found.isEmpty()) {
            throw ApiException.notFound("INVITATION_INVALID", "The invitation is not valid.");
        }
        return found.get(0);
    }

    private String newToken() {
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String digest(String token) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is not available", failure);
        }
    }
}
