package edu.cst3492.tripsync.trip;

import edu.cst3492.tripsync.shared.Times;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Date driven lifecycle transitions (AR-08, BR-24).
 *
 * <p>Evaluated in the trip's main time zone on access and on key operations. A transition fires once
 * because the state itself changes. Expiry stays a flag and never becomes a seventh state.
 */
@ApplicationScoped
public class TripLifecycle {

    @PersistenceContext
    private EntityManager em;

    @Inject
    private Clock clock;

    @Transactional
    public void refresh(long tripId) {
        TripEntity trip = em.find(TripEntity.class, tripId);
        if (trip == null || trip.deleted || trip.zone == null) {
            return;
        }
        apply(trip);
    }

    /** Periodic sweep: every five minutes, every live trip is reconciled in its own zone. */
    @Transactional
    public void sweep() {
        List<TripEntity> live = em.createQuery("select t from TripEntity t where t.deleted = false "
                        + "and t.zone is not null and t.state in :states", TripEntity.class)
                .setParameter("states", List.of(TripState.COLLECTING, TripState.SCHEDULING,
                        TripState.PUBLISHED, TripState.ONGOING))
                .getResultList();
        for (TripEntity trip : live) {
            apply(trip);
        }
    }

    private void apply(TripEntity trip) {
        LocalDate today = Times.today(clock, trip.zone);

        if (trip.state == TripState.COLLECTING && trip.windowEnd != null
                && today.isAfter(trip.windowEnd) && !trip.expired) {
            trip.expired = true;
            trip.rev++;
        }
        if (trip.state == TripState.SCHEDULING && trip.hasDates()
                && today.isAfter(trip.endDay) && !trip.expired) {
            trip.expired = true;
            trip.rev++;
        }
        if (trip.state == TripState.PUBLISHED && trip.hasDates() && !today.isBefore(trip.startDay)) {
            trip.state = TripState.ONGOING;
            trip.rev++;
        }
        if (trip.state == TripState.ONGOING && trip.hasDates() && today.isAfter(trip.endDay)) {
            trip.state = TripState.COMPLETED;
            trip.rev++;
        }
    }
}
