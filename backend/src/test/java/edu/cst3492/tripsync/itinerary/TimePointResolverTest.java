package edu.cst3492.tripsync.itinerary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cst3492.tripsync.shared.ApiException;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Q2 resolution of local wall times and the BR-21 example of a cross zone transfer.
 */
class TimePointResolverTest {

    @Test
    @DisplayName("Q2 · a local time that does not exist is rejected")
    void rejectsNonExistentLocalTime() {
        ApiException failure = assertThrows(ApiException.class, () -> TimePointResolver.resolve(
                LocalDateTime.parse("2027-03-14T02:30"), "America/New_York", null, "start.local"));

        assertEquals(422, failure.status());
        assertEquals("LOCAL_TIME_NOT_FOUND", failure.code());
        assertEquals("start.local", failure.field());
    }

    @Test
    @DisplayName("Q2 · an ambiguous local time requires a chosen offset")
    void requiresOffsetForAmbiguousLocalTime() {
        ApiException failure = assertThrows(ApiException.class, () -> TimePointResolver.resolve(
                LocalDateTime.parse("2027-11-07T01:30"), "America/New_York", null, "start.local"));
        assertEquals("AMBIGUOUS_LOCAL_TIME", failure.code());

        TimePointResolver.Resolved daylight = TimePointResolver.resolve(
                LocalDateTime.parse("2027-11-07T01:30"), "America/New_York", "-04:00", "start.local");
        assertEquals(LocalDateTime.parse("2027-11-07T05:30"), daylight.utc());

        TimePointResolver.Resolved standard = TimePointResolver.resolve(
                LocalDateTime.parse("2027-11-07T01:30"), "America/New_York", "-05:00", "start.local");
        assertEquals(LocalDateTime.parse("2027-11-07T06:30"), standard.utc());

        ApiException mismatch = assertThrows(ApiException.class, () -> TimePointResolver.resolve(
                LocalDateTime.parse("2027-11-07T01:30"), "America/New_York", "+09:00", "start.local"));
        assertEquals("INVALID_OFFSET", mismatch.code());
    }

    @Test
    @DisplayName("BR-21 · Tokyo 10:00 to Bangkok 15:00 on the same day takes seven hours")
    void crossZoneTransferUsesRealInstants() {
        TimePointResolver.Resolved departure = TimePointResolver.resolve(
                LocalDateTime.parse("2027-06-04T10:00"), "Asia/Tokyo", null, "start.local");
        TimePointResolver.Resolved arrival = TimePointResolver.resolve(
                LocalDateTime.parse("2027-06-04T15:00"), "Asia/Bangkok", null, "end.local");

        assertEquals(LocalDateTime.parse("2027-06-04T01:00"), departure.utc());
        assertEquals(LocalDateTime.parse("2027-06-04T08:00"), arrival.utc());
        assertEquals(Duration.ofHours(7), Duration.between(departure.utc(), arrival.utc()));
    }

    @Test
    @DisplayName("An unknown zone and a missing local time are rejected with the field")
    void rejectsInvalidInput() {
        ApiException zone = assertThrows(ApiException.class, () -> TimePointResolver.resolve(
                LocalDateTime.parse("2027-06-04T10:00"), "Mars/Olympus", null, "end.zone"));
        assertEquals("INVALID_ZONE", zone.code());

        ApiException missing = assertThrows(ApiException.class, () -> TimePointResolver.resolve(
                null, "Asia/Tokyo", null, "end.local"));
        assertEquals("INVALID_TIME", missing.code());
    }

    @Test
    @DisplayName("Keeping the wall time reports a daylight saving edge")
    void keepingWallTimeReportsEdge() {
        TimePointResolver.Resolved exact = TimePointResolver.resolveKeepingWallTime(
                LocalDateTime.parse("2027-06-04T10:00"), "Asia/Tokyo");
        assertTrue(exact.exact());

        TimePointResolver.Resolved edge = TimePointResolver.resolveKeepingWallTime(
                LocalDateTime.parse("2027-11-07T01:30"), "America/New_York");
        assertFalse(edge.exact());
        assertEquals(LocalDateTime.parse("2027-11-07T05:30"), edge.utc());
    }
}
