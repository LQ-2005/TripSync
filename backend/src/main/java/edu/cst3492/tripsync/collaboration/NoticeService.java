package edu.cst3492.tripsync.collaboration;

import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipStatus;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.trip.TripEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * M10 in-app notifications. Notices are written inside the caller's trip transaction so that the
 * change and its notification succeed or fail together. Targets are links, not grants: opening one
 * re-checks current membership on the server.
 */
@ApplicationScoped
public class NoticeService {

    public static final String JOIN = "JOIN";
    public static final String INVITE = "INVITE";
    public static final String TRANSFER = "TRANSFER";
    public static final String PROPOSAL = "PROPOSAL";
    public static final String DATES = "DATES";
    public static final String PUBLISH = "PUBLISH";
    public static final String REOPEN = "REOPEN";
    public static final String CANCEL = "CANCEL";
    public static final String CHANGES = "CHANGES";
    public static final String INTRATRIP = "INTRATRIP";
    public static final String JOB = "JOB";
    public static final String SHARE = "SHARE";

    @PersistenceContext
    private EntityManager em;

    @Inject
    private AccessGuard access;

    @Inject
    private Clock clock;

    /** Notify every active member of the trip except the actor. */
    public void notifyMembers(TripEntity trip, Long excludeAccountId, String kind, String target) {
        List<MembershipEntity> members = em.createQuery("select m from MembershipEntity m "
                        + "where m.tripId = :trip and m.status = :status", MembershipEntity.class)
                .setParameter("trip", trip.id)
                .setParameter("status", MembershipStatus.ACTIVE)
                .getResultList();
        for (MembershipEntity member : members) {
            if (excludeAccountId != null && excludeAccountId.equals(member.userId)) {
                continue;
            }
            persist(member.userId, trip.id, kind, target);
        }
    }

    /** Notify one account, e.g. the organiser or the incoming organiser. */
    public void notifyUser(Long recipientAccountId, Long tripId, String kind, String target) {
        if (recipientAccountId == null || tripId == null) {
            return;
        }
        persist(recipientAccountId, tripId, kind, target);
    }

    private void persist(Long recipient, Long tripId, String kind, String target) {
        NoticeEntity notice = new NoticeEntity();
        notice.recipient = recipient;
        notice.tripId = tripId;
        notice.kind = kind;
        notice.target = target == null ? "/trips/" + tripId : target;
        notice.createdAt = Times.now(clock);
        em.persist(notice);
    }

    public CollaborationViews.Inbox inbox(long accountId) {
        access.requireAccount();
        List<NoticeEntity> rows = em.createQuery("select n from NoticeEntity n where n.recipient = :user "
                        + "order by n.createdAt desc, n.id desc", NoticeEntity.class)
                .setParameter("user", accountId)
                .setMaxResults(200)
                .getResultList();
        CollaborationViews.Inbox inbox = new CollaborationViews.Inbox();
        inbox.entries = new ArrayList<>();
        long unread = 0;
        for (NoticeEntity row : rows) {
            CollaborationViews.Notice view = new CollaborationViews.Notice();
            view.id = row.id;
            view.kind = row.kind;
            view.tripId = row.tripId;
            view.target = row.target;
            view.createdAt = Times.iso(row.createdAt);
            view.read = row.readAt != null;
            if (!view.read) {
                unread++;
            }
            inbox.entries.add(view);
        }
        inbox.unread = unread;
        return inbox;
    }

    public long unread(long accountId) {
        return em.createQuery("select count(n) from NoticeEntity n "
                        + "where n.recipient = :user and n.readAt is null", Long.class)
                .setParameter("user", accountId)
                .getSingleResult();
    }

    @Transactional
    public void markRead(long accountId, long noticeId) {
        access.requireAccount();
        NoticeEntity notice = em.find(NoticeEntity.class, noticeId);
        if (notice == null || notice.recipient == null || notice.recipient.longValue() != accountId) {
            throw ApiException.notFound("NOTICE_NOT_FOUND", "The notification is not available.");
        }
        if (notice.readAt == null) {
            notice.readAt = Times.now(clock);
        }
    }

    @Transactional
    public void markAllRead(long accountId) {
        access.requireAccount();
        LocalDateTime now = Times.now(clock);
        em.createQuery("update NoticeEntity n set n.readAt = :now "
                        + "where n.recipient = :user and n.readAt is null")
                .setParameter("now", now)
                .setParameter("user", accountId)
                .executeUpdate();
    }
}
