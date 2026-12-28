package edu.cst3492.tripsync.itinerary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cst3492.tripsync.proposal.ProposalCategory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A3 three level schedule validation (BR-21).
 */
class ScheduleValidatorTest {

    private static final LocalDate START = LocalDate.of(2027, 6, 1);
    private static final LocalDate END = LocalDate.of(2027, 6, 7);

    private static ScheduleValidator.Entry entry(Long itemId, long proposalId, ProposalCategory category,
                                                 String start, String end, String fromPlace, String toPlace) {
        LocalDateTime from = LocalDateTime.parse(start);
        LocalDateTime to = LocalDateTime.parse(end);
        return new ScheduleValidator.Entry(itemId, proposalId, category, from, to, from, to,
                1L, fromPlace, null, null, 1L, toPlace, null, null, List.of());
    }

    private static ScheduleValidator.Entry entryWithHours(long itemId, long proposalId,
                                                         ProposalCategory category, String start, String end,
                                                         List<String> hours) {
        LocalDateTime from = LocalDateTime.parse(start);
        LocalDateTime to = LocalDateTime.parse(end);
        return new ScheduleValidator.Entry(itemId, proposalId, category, from, to, from, to,
                1L, "Museum", null, null, 1L, "Museum", null, null, hours);
    }

    private static List<ScheduleValidator.Warning> validate(List<ScheduleValidator.Entry> entries) {
        return ScheduleValidator.validate(entries, START, END);
    }

    private static boolean hasId(List<ScheduleValidator.Warning> warnings, String prefix) {
        return warnings.stream().anyMatch(warning -> warning.id().startsWith(prefix));
    }

    @Test
    @DisplayName("Overlapping occupied intervals are an error")
    void overlapIsAnError() {
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T09:00", "2027-06-04T11:00", "Museum", "Museum"),
                entry(2L, 11L, ProposalCategory.FOOD, "2027-06-04T10:30", "2027-06-04T12:00", "Cafe", "Cafe")));

        assertTrue(hasId(warnings, "OVERLAP-"));
        assertFalse(hasId(warnings, "TRANSFER-"));
        assertEquals(List.of(1L, 2L), warnings.stream().filter(w -> w.id().startsWith("OVERLAP-"))
                .findFirst().orElseThrow().itemIds());
        assertTrue(ScheduleValidator.hasErrors(warnings));
    }

    @Test
    @DisplayName("Touching endpoints are allowed and the same place needs no buffer")
    void adjacentEntriesAreAllowed() {
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T09:00", "2027-06-04T11:00", "Museum", "Museum"),
                entry(2L, 11L, ProposalCategory.FOOD, "2027-06-04T11:00", "2027-06-04T12:00", "Museum", "Museum")));

        assertTrue(warnings.isEmpty());
        assertFalse(ScheduleValidator.hasErrors(warnings));
    }

    @Test
    @DisplayName("Only accommodation is exempt from the overlap check")
    void accommodationMayOverlap() {
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.ACCOMMODATION, "2027-06-01T20:00", "2027-06-02T08:00", "Hotel", "Hotel"),
                entry(2L, 11L, ProposalCategory.SIGHTSEEING, "2027-06-01T21:00", "2027-06-01T22:00", "Museum", "Museum")));

        assertFalse(hasId(warnings, "OVERLAP-"));
        assertFalse(ScheduleValidator.hasErrors(warnings));
    }

    @Test
    @DisplayName("Only accommodation, transport and other may cross midnight")
    void crossNightRules() {
        List<ScheduleValidator.Warning> blocked = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T23:00", "2027-06-05T01:00", "Museum", "Museum")));
        assertTrue(hasId(blocked, "CROSS_NIGHT-"));

        List<ScheduleValidator.Warning> allowed = validate(List.of(
                entry(1L, 10L, ProposalCategory.TRANSPORTATION, "2027-06-04T23:00", "2027-06-05T01:00", "Station", "Station")));
        assertFalse(hasId(allowed, "CROSS_NIGHT-"));
        assertFalse(ScheduleValidator.hasErrors(allowed));
    }

    @Test
    @DisplayName("A non positive duration and an activity outside the trip are errors")
    void durationAndRangeAreErrors() {
        List<ScheduleValidator.Warning> duration = validate(List.of(
                entry(1L, 10L, ProposalCategory.FOOD, "2027-06-04T12:00", "2027-06-04T11:00", "Cafe", "Cafe")));
        assertTrue(hasId(duration, "DURATION-"));

        List<ScheduleValidator.Warning> range = validate(List.of(
                entry(1L, 10L, ProposalCategory.FOOD, "2027-06-08T12:00", "2027-06-08T13:00", "Cafe", "Cafe")));
        assertTrue(hasId(range, "RANGE-"));
    }

    @Test
    @DisplayName("The same proposal twice on one day is a warning, not an error")
    void sameDayRepeatIsAWarning() {
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T09:00", "2027-06-04T10:00", "Museum", "Museum"),
                entry(2L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T14:00", "2027-06-04T15:00", "Museum", "Museum")));

        assertTrue(hasId(warnings, "DUPLICATE-"));
        assertFalse(ScheduleValidator.hasErrors(warnings));
    }

    @Test
    @DisplayName("The same proposal three times on one day gets three distinct duplicate warning ids")
    void sameDayRepeatThreeTimesGetsDistinctIds() {
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T09:00", "2027-06-04T10:00", "Museum", "Museum"),
                entry(2L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T12:00", "2027-06-04T13:00", "Museum", "Museum"),
                entry(3L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T15:00", "2027-06-04T16:00", "Museum", "Museum")));

        List<String> duplicateIds = warnings.stream()
                .map(ScheduleValidator.Warning::id)
                .filter(id -> id.startsWith("DUPLICATE-"))
                .toList();
        assertEquals(3, duplicateIds.size());
        assertEquals(3, new java.util.HashSet<>(duplicateIds).size());
        assertFalse(ScheduleValidator.hasErrors(warnings));
    }

    @Test
    @DisplayName("An insufficient transfer time is a warning that can be acknowledged")
    void shortTransferIsAWarning() {
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T09:00", "2027-06-04T10:00", "Museum", "Museum"),
                entry(2L, 11L, ProposalCategory.FOOD, "2027-06-04T10:10", "2027-06-04T11:00", "Cafe", "Cafe")));

        assertTrue(hasId(warnings, "TRANSFER-"));
        assertEquals(ScheduleValidator.LEVEL_WARNING,
                warnings.stream().filter(warning -> warning.id().startsWith("TRANSFER-"))
                        .findFirst().orElseThrow().level());
        assertFalse(ScheduleValidator.hasErrors(warnings));
    }

    @Test
    @DisplayName("Known closing hours produce a warning that can be acknowledged")
    void outsideOpeningHoursIsAWarning() {
        List<String> hours = List.of(
                "Monday: 9:00 AM – 5:00 PM",
                "Tuesday: 9:00 AM – 5:00 PM",
                "Wednesday: Closed",
                "Thursday: Open 24 hours",
                "Friday: 9:00 AM – 12:00 PM, 1:00 PM – 6:00 PM",
                "Saturday: 10:00 AM – 4:00 PM",
                "Sunday: 10:00 AM – 4:00 PM");

        // 2027-06-04 is a Friday: 18:00 is after the 6 PM close.
        List<ScheduleValidator.Warning> late = validate(List.of(
                entryWithHours(1L, 10L, ProposalCategory.SIGHTSEEING,
                        "2027-06-04T17:00", "2027-06-04T18:30", hours)));
        assertTrue(hasId(late, "HOURS-"));
        assertEquals(ScheduleValidator.LEVEL_WARNING,
                late.stream().filter(warning -> warning.id().startsWith("HOURS-"))
                        .findFirst().orElseThrow().level());
        assertFalse(ScheduleValidator.hasErrors(late));

        // 2027-06-02 is a Wednesday marked Closed.
        List<ScheduleValidator.Warning> closed = validate(List.of(
                entryWithHours(1L, 10L, ProposalCategory.FOOD,
                        "2027-06-02T10:00", "2027-06-02T11:00", hours)));
        assertTrue(hasId(closed, "HOURS-"));

        // Inside the opening range and during the lunch break split.
        List<ScheduleValidator.Warning> inside = validate(List.of(
                entryWithHours(1L, 10L, ProposalCategory.FOOD,
                        "2027-06-04T09:30", "2027-06-04T11:30", hours)));
        assertFalse(hasId(inside, "HOURS-"));
    }

    @Test
    @DisplayName("Unknown or missing opening hours never imply closure")
    void unknownHoursDoNotWarn() {
        List<ScheduleValidator.Warning> none = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T23:00", "2027-06-04T23:30", "Museum", "Museum")));
        assertFalse(hasId(none, "HOURS-"));

        List<String> partial = List.of("Monday: 9:00 AM – 5:00 PM");
        List<ScheduleValidator.Warning> missingDay = validate(List.of(
                entryWithHours(1L, 10L, ProposalCategory.SIGHTSEEING,
                        "2027-06-04T23:00", "2027-06-04T23:30", partial)));
        assertFalse(hasId(missingDay, "HOURS-"));

        List<String> unparseable = List.of("Friday: see website");
        List<ScheduleValidator.Warning> unknown = validate(List.of(
                entryWithHours(1L, 10L, ProposalCategory.SIGHTSEEING,
                        "2027-06-04T23:00", "2027-06-04T23:30", unparseable)));
        assertFalse(hasId(unknown, "HOURS-"));
    }

    @Test
    @DisplayName("Draft entries without ids get distinct warning ids so each risk is acknowledged on its own")
    void newEntriesGetUniqueWarningIds() {
        // Three new entries back to back: every hop is a short transfer warning.
        List<ScheduleValidator.Warning> warnings = validate(List.of(
                entry(1L, 10L, ProposalCategory.SIGHTSEEING, "2027-06-04T09:00", "2027-06-04T10:00", "Museum", "Museum"),
                entry(null, 11L, ProposalCategory.FOOD, "2027-06-04T10:05", "2027-06-04T11:00", "Cafe", "Cafe"),
                entry(null, 12L, ProposalCategory.SIGHTSEEING, "2027-06-04T11:10", "2027-06-04T12:00", "Park", "Park"),
                entry(null, 13L, ProposalCategory.FOOD, "2027-06-04T12:10", "2027-06-04T13:00", "Bistro", "Bistro")));

        List<String> transferIds = warnings.stream()
                .map(ScheduleValidator.Warning::id)
                .filter(id -> id.startsWith("TRANSFER-"))
                .toList();
        assertEquals(3, transferIds.size());
        assertEquals(3, new java.util.HashSet<>(transferIds).size());
    }

    @Test
    @DisplayName("An empty schedule has nothing to report")
    void emptyScheduleIsClean() {
        assertTrue(validate(List.of()).isEmpty());
    }
}
