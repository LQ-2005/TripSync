package edu.cst3492.tripsync.review;

/**
 * Member opinion on the current plan revision. Only the latest row per member and revision counts.
 */
public enum FeedbackDecision {
    CONFIRMED,
    CHANGES,
    PENDING
}
