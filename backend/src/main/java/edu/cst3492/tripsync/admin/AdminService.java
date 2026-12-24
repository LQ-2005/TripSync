package edu.cst3492.tripsync.admin;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.trip.DestinationEntity;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * M12 platform administration. Administrators see account and trip basics, aggregate metrics and
 * audit rows only. They never read private itineraries, conversations or passwords, and they never
 * edit a trip or vote on behalf of a member.
 */
@ApplicationScoped
public class AdminService {

    private static final int MAX_REASON = 255;

    @PersistenceContext
    private EntityManager em;

    @Inject
    private AccessGuard access;

    @Inject
    private Clock clock;

    public AccountEntity requireAdmin() {
        AccountEntity account = access.requireAccount();
        if (!account.admin) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Administrator access is required.");
        }
        return account;
    }

    public AdminViews.Metrics metrics() {
        requireAdmin();
        AdminViews.Metrics metrics = new AdminViews.Metrics();
        metrics.users = em.createQuery("select count(a) from AccountEntity a", Long.class).getSingleResult();
        metrics.trips = em.createQuery("select count(t) from TripEntity t where t.deleted = false", Long.class)
                .getSingleResult();
        metrics.active = em.createQuery("select count(t) from TripEntity t where t.deleted = false "
                        + "and t.expired = false and t.suspended = false "
                        + "and t.state in :states", Long.class)
                .setParameter("states", List.of(TripState.COLLECTING, TripState.SCHEDULING,
                        TripState.PUBLISHED, TripState.ONGOING))
                .getSingleResult();

        // Registration trend of the last six months, oldest first.
        metrics.registrations = new ArrayList<>();
        YearMonth current = YearMonth.now(clock);
        Map<YearMonth, Long> perMonth = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) {
            perMonth.put(current.minusMonths(i), 0L);
        }
        List<AccountEntity> accounts = em.createQuery("select a from AccountEntity a", AccountEntity.class)
                .getResultList();
        for (AccountEntity account : accounts) {
            if (account.registeredAt == null) {
                continue;
            }
            YearMonth month = YearMonth.from(account.registeredAt);
            if (perMonth.containsKey(month)) {
                perMonth.put(month, perMonth.get(month) + 1);
            }
        }
        for (Map.Entry<YearMonth, Long> entry : perMonth.entrySet()) {
            AdminViews.Bucket bucket = new AdminViews.Bucket();
            bucket.label = entry.getKey().format(DateTimeFormatter.ofPattern("yyyy-MM"));
            bucket.count = entry.getValue();
            metrics.registrations.add(bucket);
        }

        // Status distribution of live trips; expired, suspended and deleted trips are excluded.
        metrics.states = new ArrayList<>();
        for (TripState state : TripState.values()) {
            long count = em.createQuery("select count(t) from TripEntity t where t.deleted = false "
                            + "and t.expired = false and t.suspended = false and t.state = :state", Long.class)
                    .setParameter("state", state)
                    .getSingleResult();
            AdminViews.Bucket bucket = new AdminViews.Bucket();
            bucket.label = state.name();
            bucket.count = count;
            metrics.states.add(bucket);
        }

        // Popular destinations among live trips.
        List<Object[]> cityRows = em.createQuery("select d.name, count(t) from DestinationEntity d, TripEntity t "
                        + "where d.tripId = t.id and d.retiredAt is null and t.deleted = false "
                        + "and t.expired = false and t.suspended = false group by d.name "
                        + "order by count(t) desc, d.name", Object[].class)
                .setMaxResults(5)
                .getResultList();
        metrics.cities = new ArrayList<>();
        for (Object[] row : cityRows) {
            AdminViews.Bucket bucket = new AdminViews.Bucket();
            bucket.label = String.valueOf(row[0]);
            bucket.count = ((Number) row[1]).longValue();
            metrics.cities.add(bucket);
        }

        metrics.recent = logs(10);
        return metrics;
    }

    public List<AdminViews.AdminUser> users(String query) {
        requireAdmin();
        String pattern = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase() + "%";
        List<AccountEntity> rows = pattern == null
                ? em.createQuery("select a from AccountEntity a order by a.id", AccountEntity.class)
                        .setMaxResults(200).getResultList()
                : em.createQuery("select a from AccountEntity a where lower(a.displayName) like :q "
                                + "or lower(a.email) like :q order by a.id", AccountEntity.class)
                        .setParameter("q", pattern).setMaxResults(200).getResultList();
        List<AdminViews.AdminUser> views = new ArrayList<>();
        for (AccountEntity row : rows) {
            views.add(userView(row));
        }
        return views;
    }

    public List<AdminViews.AdminTrip> trips(String query) {
        requireAdmin();
        String pattern = query == null || query.isBlank() ? null : "%" + query.trim().toLowerCase() + "%";
        List<TripEntity> rows = pattern == null
                ? em.createQuery("select t from TripEntity t where t.deleted = false order by t.id desc",
                                TripEntity.class)
                        .setMaxResults(200).getResultList()
                : em.createQuery("select t from TripEntity t where t.deleted = false "
                                + "and lower(t.title) like :q order by t.id desc", TripEntity.class)
                        .setParameter("q", pattern).setMaxResults(200).getResultList();
        List<AdminViews.AdminTrip> views = new ArrayList<>();
        for (TripEntity row : rows) {
            views.add(tripView(row));
        }
        return views;
    }

    @Transactional
    public AdminViews.AdminUser restrictUser(long adminAccountId, long userId, Boolean restricted, String reason) {
        requireAdmin();
        String clean = requireReason(reason);
        AccountEntity target = em.find(AccountEntity.class, userId);
        if (target == null) {
            throw ApiException.notFound("USER_NOT_FOUND", "The account is not available.");
        }
        if (target.id.longValue() == adminAccountId) {
            throw ApiException.conflict("CANNOT_RESTRICT_SELF", "An administrator cannot disable their own account.",
                    null, null);
        }
        boolean value = Boolean.TRUE.equals(restricted);
        target.disabled = value;
        target.rev++;
        audit(adminAccountId, value ? "DISABLE_USER" : "RESTORE_USER", "user:" + userId, clean);
        return userView(target);
    }

    @Transactional
    public AdminViews.AdminTrip restrictTrip(long adminAccountId, long tripId, Boolean restricted, String reason) {
        requireAdmin();
        String clean = requireReason(reason);
        TripEntity trip = em.find(TripEntity.class, tripId);
        if (trip == null || trip.deleted) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        boolean value = Boolean.TRUE.equals(restricted);
        trip.suspended = value;
        trip.rev++;
        // Lifting a suspension only restores access; it never undoes a cancellation.
        audit(adminAccountId, value ? "SUSPEND_TRIP" : "RESTORE_TRIP", "trip:" + tripId, clean);
        return tripView(trip);
    }

    public List<AdminViews.Audit> logs(int limit) {
        requireAdmin();
        List<AdminActionEntity> rows = em.createQuery("select a from AdminActionEntity a "
                        + "order by a.happenedAt desc, a.id desc", AdminActionEntity.class)
                .setMaxResults(limit)
                .getResultList();
        List<AdminViews.Audit> views = new ArrayList<>();
        for (AdminActionEntity row : rows) {
            AdminViews.Audit view = new AdminViews.Audit();
            AccountEntity actor = row.actor == null ? null : em.find(AccountEntity.class, row.actor);
            view.actor = actor == null ? "system" : actor.displayName;
            view.at = Times.iso(row.happenedAt);
            view.target = row.subject;
            view.action = row.action;
            view.reason = row.reason;
            views.add(view);
        }
        return views;
    }

    public List<AdminViews.Audit> logs() {
        return logs(200);
    }

    private AdminViews.AdminUser userView(AccountEntity account) {
        AdminViews.AdminUser view = new AdminViews.AdminUser();
        view.id = account.id;
        view.name = account.displayName;
        view.disabled = account.disabled;
        return view;
    }

    private AdminViews.AdminTrip tripView(TripEntity trip) {
        AdminViews.AdminTrip view = new AdminViews.AdminTrip();
        view.id = trip.id;
        view.title = trip.title;
        view.state = trip.state == null ? null : trip.state.name();
        view.suspended = trip.suspended;
        return view;
    }

    private String requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("REASON_REQUIRED", "Provide a reason for the restriction.", "reason");
        }
        String clean = reason.trim();
        if (clean.length() > MAX_REASON) {
            throw ApiException.badRequest("REASON_TOO_LONG", "Use at most " + MAX_REASON + " characters.", "reason");
        }
        return clean;
    }

    private void audit(long actorId, String action, String subject, String reason) {
        AdminActionEntity row = new AdminActionEntity();
        row.actor = actorId;
        row.action = action;
        row.subject = subject;
        row.reason = reason;
        row.happenedAt = Times.now(clock);
        em.persist(row);
    }
}
