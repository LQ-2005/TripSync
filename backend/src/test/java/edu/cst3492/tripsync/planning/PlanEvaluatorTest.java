package edu.cst3492.tripsync.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cst3492.tripsync.itinerary.ScheduleValidator;
import edu.cst3492.tripsync.shared.Views;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Candidate drafts are checked with the same A3 rules as manual edits, plus suggestion level warnings.
 */
class PlanEvaluatorTest {

    private static PlanContext context() {
        PlanContext ctx = new PlanContext();
        ctx.tripId = 1L;
        ctx.zone = "Asia/Tokyo";
        ctx.startDay = LocalDate.of(2027, 6, 1);
        ctx.endDay = LocalDate.of(2027, 6, 2);
        ctx.days = 2;
        ctx.state = "SCHEDULING";
        PlanContext.CityInfo city = new PlanContext.CityInfo();
        city.id = 1L;
        city.name = "Tokyo";
        city.zone = "Asia/Tokyo";
        ctx.cities.add(city);
        PlanContext.ProposalInfo museum = new PlanContext.ProposalInfo();
        museum.id = 11L;
        museum.name = "Museum";
        museum.category = "SIGHTSEEING";
        museum.cityId = 1L;
        museum.location = "Museum";
        museum.durationMinutes = 120;
        ctx.proposals.add(museum);
        PlanContext.ProposalInfo ramen = new PlanContext.ProposalInfo();
        ramen.id = 12L;
        ramen.name = "Ramen";
        ramen.category = "FOOD";
        ramen.cityId = 1L;
        ramen.location = "Ramen";
        ramen.durationMinutes = 90;
        ctx.proposals.add(ramen);
        return ctx;
    }

    private static Views.Point point(String local) {
        Views.Point point = new Views.Point();
        point.cityId = 1L;
        point.place = "Museum";
        point.local = local;
        point.zone = "Asia/Tokyo";
        return point;
    }

    private static PlanningViews.Change add(long proposalId, String start, String end) {
        PlanningViews.Change change = new PlanningViews.Change();
        change.kind = "ADD";
        change.proposalId = proposalId;
        change.start = point(start);
        change.end = end == null ? null : point(end);
        return change;
    }

    private static boolean hasError(List<Views.Warning> warnings, String prefix) {
        return warnings.stream().anyMatch(warning -> warning.level.equals(ScheduleValidator.LEVEL_ERROR)
                && warning.id.startsWith(prefix));
    }

    @Test
    @DisplayName("A clean draft on an empty day has no errors")
    void cleanDraftHasNoErrors() {
        List<Views.Warning> warnings = PlanEvaluator.evaluate(context(),
                List.of(add(11L, "2027-06-01T09:00", "2027-06-01T11:00")));

        assertFalse(hasError(warnings, "OVERLAP-"));
        assertFalse(hasError(warnings, "DRAFT-"));
    }

    @Test
    @DisplayName("A draft overlapping an existing item is a blocking error")
    void overlapWithExistingItemIsAnError() {
        PlanContext ctx = context();
        PlanContext.ItemInfo existing = new PlanContext.ItemInfo();
        existing.id = 1L;
        existing.proposalId = 11L;
        existing.name = "Museum";
        existing.category = "SIGHTSEEING";
        existing.startLocal = LocalDateTime.parse("2027-06-01T09:00");
        existing.endLocal = LocalDateTime.parse("2027-06-01T11:00");
        existing.startUtc = LocalDateTime.parse("2027-06-01T00:00");
        existing.endUtc = LocalDateTime.parse("2027-06-01T02:00");
        existing.startZone = "Asia/Tokyo";
        existing.endZone = "Asia/Tokyo";
        existing.fromCity = 1L;
        existing.toCity = 1L;
        existing.fromPlace = "Museum";
        existing.toPlace = "Museum";
        ctx.items.add(existing);

        List<Views.Warning> warnings = PlanEvaluator.evaluate(ctx,
                List.of(add(12L, "2027-06-01T10:30", "2027-06-01T12:00")));

        assertTrue(hasError(warnings, "OVERLAP-"));
    }

    @Test
    @DisplayName("A draft missing its end time is rejected as DRAFT")
    void incompleteDraftIsRejected() {
        List<Views.Warning> warnings = PlanEvaluator.evaluate(context(),
                List.of(add(11L, "2027-06-01T09:00", null)));

        assertTrue(hasError(warnings, "DRAFT-ADD"));
    }

    @Test
    @DisplayName("Suggestion level warnings flag empty days without blocking the draft")
    void suggestionsFlagEmptyDays() {
        List<Views.Warning> warnings = PlanEvaluator.evaluate(context(), List.of());

        assertTrue(warnings.stream().noneMatch(warning -> warning.level.equals(ScheduleValidator.LEVEL_ERROR)));
        assertTrue(warnings.stream().anyMatch(warning -> warning.id.equals("EMPTY_DAY-2027-06-01")
                && warning.level.equals(ScheduleValidator.LEVEL_SUGGESTION)));
        assertTrue(warnings.stream().anyMatch(warning -> warning.id.equals("EMPTY_DAY-2027-06-02")));
        assertEquals(2, warnings.size());
    }
}
