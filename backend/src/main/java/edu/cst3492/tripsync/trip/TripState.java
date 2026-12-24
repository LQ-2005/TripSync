package edu.cst3492.tripsync.trip;

/**
 * The six formal trip states. Expired, suspended and deleted are separate flags, never states.
 */
public enum TripState {
    COLLECTING,
    SCHEDULING,
    PUBLISHED,
    ONGOING,
    COMPLETED,
    CANCELLED
}
