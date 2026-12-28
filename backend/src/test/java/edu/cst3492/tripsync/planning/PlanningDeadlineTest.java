package edu.cst3492.tripsync.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlanningDeadlineTest {
    private static final Instant START = Instant.parse("2026-12-28T00:00:00Z");
    private static final LocalDateTime SUBMITTED = LocalDateTime.ofInstant(START, ZoneOffset.UTC);

    @Test
    void timeSpentQueuedCountsTowardsTheBudget() {
        Clock clock = Clock.fixed(START.plusSeconds(89), ZoneOffset.UTC);
        assertEquals(1_000_000_000L, new PlanningDeadline(clock, SUBMITTED).remainingNanos());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"final\":{\"changes\":[]}}", "{\"tool\":\"listPreferences\"}"})
    void replyAtDeadlineCannotFinishOrInvokeTools(String reply) {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(START.plusSeconds(89), START.plusSeconds(90));
        AgentModel model = new AgentModel() {
            public boolean available() { return true; }
            public String complete(String system, String user) { return reply; }
        };
        AgentTools tools = mock(AgentTools.class);
        PlanningDeadline deadline = new PlanningDeadline(clock, SUBMITTED);
        AgentException failure = assertThrows(AgentException.class, () ->
                AgentEngine.run(new PlanContext(), new PlanningViews.Plan(), model, tools, deadline));
        assertEquals("TIMEOUT", failure.code());
        verifyNoInteractions(tools);
    }
}
