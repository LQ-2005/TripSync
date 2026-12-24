package edu.cst3492.tripsync.trip;

import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;

/**
 * Runs the date driven reconciliation every five minutes. Access and key operations still recheck
 * the lifecycle, so a missed tick can never let a stale state be used.
 */
@Singleton
public class LifecycleScheduler {

    @Inject
    private TripLifecycle lifecycle;

    @Schedule(minute = "*/5", hour = "*", persistent = false)
    public void tick() {
        lifecycle.sweep();
    }
}
