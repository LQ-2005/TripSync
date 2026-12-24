package edu.cst3492.tripsync.shared;

import edu.cst3492.tripsync.trip.TripEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.function.Function;

/**
 * Single write path for everything that touches the constraints of one trip.
 *
 * <p>A short JTA transaction locks the trip row, reads the latest committed state and only then runs
 * the command. Validation, change, version bump, audit and notification succeed or fail together.
 * External services are never called while the lock is held.
 */
@ApplicationScoped
public class TripWriteGuard {

    @PersistenceContext
    private EntityManager em;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public <T> T inTrip(long tripId, Function<TripEntity, T> command) {
        TripEntity trip = em.find(TripEntity.class, tripId, LockModeType.PESSIMISTIC_WRITE);
        if (trip == null || trip.deleted) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return command.apply(trip);
    }
}
