package edu.cst3492.tripsync.planning;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** A single budget from persisted submission time, including queueing and draft enrichment. */
final class PlanningDeadline {
    private final Clock clock;
    private final Instant end;

    PlanningDeadline(Clock clock, LocalDateTime submittedUtc) {
        this.clock = clock;
        this.end = submittedUtc.toInstant(ZoneOffset.UTC).plusMillis(AgentEngine.DEADLINE_MILLIS);
    }

    long remainingNanos() {
        return Math.max(0L, Duration.between(clock.instant(), end).toNanos());
    }

    void check() {
        if (remainingNanos() == 0) {
            throw new AgentException("TIMEOUT", "The planning request exceeded 90 seconds.");
        }
    }
}
