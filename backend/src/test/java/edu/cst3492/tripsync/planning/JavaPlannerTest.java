package edu.cst3492.tripsync.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A5 Java fallback planner: deterministic ranking, daily limits, preserved entries and explained omissions.
 */
class JavaPlannerTest {

    private static PlanContext.ProposalInfo proposal(long id, String name, String category, int minutes, Double score) {
        PlanContext.ProposalInfo info = new PlanContext.ProposalInfo();
        info.id = id;
        info.name = name;
        info.category = category;
        info.cityId = 1L;
        info.location = name;
        info.durationMinutes = minutes;
        info.score = score;
        info.grade = "HIGH";
        return info;
    }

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
        ctx.proposals.add(proposal(11L, "Museum", "SIGHTSEEING", 120, 90.0));
        ctx.proposals.add(proposal(12L, "Ramen", "FOOD", 90, 60.0));
        ctx.proposals.add(proposal(13L, "Garden", "SIGHTSEEING", 120, 20.0));
        return ctx;
    }

    private static PlanContext.ItemInfo item(long id, long proposalId, String start, String end) {
        PlanContext.ItemInfo info = new PlanContext.ItemInfo();
        info.id = id;
        info.proposalId = proposalId;
        info.name = "Museum";
        info.category = "SIGHTSEEING";
        info.startLocal = LocalDateTime.parse(start);
        info.endLocal = LocalDateTime.parse(end);
        info.startZone = "Asia/Tokyo";
        info.endZone = "Asia/Tokyo";
        info.fromCity = 1L;
        info.toCity = 1L;
        info.fromPlace = "Museum";
        info.toPlace = "Museum";
        return info;
    }

    private static PlanningViews.Plan request(String mode, String pace, Integer maxPerDay) {
        PlanningViews.Plan plan = new PlanningViews.Plan();
        plan.mode = mode;
        plan.source = "JAVA";
        plan.pace = pace;
        plan.hours = "09:00-18:00";
        plan.maxPerDay = maxPerDay;
        return plan;
    }

    private static List<PlanningViews.Change> adds(PlanningViews.Draft draft) {
        List<PlanningViews.Change> result = new ArrayList<>();
        for (PlanningViews.Change change : draft.changes) {
            if ("ADD".equals(change.kind)) {
                result.add(change);
            }
        }
        return result;
    }

    @Test
    @DisplayName("Proposals are ranked by score and spaced by the pace break")
    void ranksByScoreWithBreak() {
        PlanningViews.Draft draft = JavaPlanner.plan(context(), request("FULL", "BALANCED", null));

        List<PlanningViews.Change> adds = adds(draft);
        assertEquals(3, adds.size());
        assertEquals(11L, adds.get(0).proposalId);
        assertEquals(12L, adds.get(1).proposalId);
        assertEquals(13L, adds.get(2).proposalId);
        assertEquals("2027-06-01T09:00", adds.get(0).start.local);
        assertEquals("2027-06-01T11:20", adds.get(1).start.local);
        assertEquals("2027-06-01T13:10", adds.get(2).start.local);
        assertEquals("Asia/Tokyo", adds.get(0).start.zone);
        assertTrue(draft.omitted.isEmpty());
    }

    @Test
    @DisplayName("The daily limit spills over to the next day and explains what did not fit")
    void dailyLimitSpillsOverAndExplainsOmission() {
        PlanningViews.Draft draft = JavaPlanner.plan(context(), request("FULL", "BALANCED", 1));

        List<PlanningViews.Change> adds = adds(draft);
        assertEquals(2, adds.size());
        assertEquals(11L, adds.get(0).proposalId);
        assertEquals("2027-06-01", adds.get(0).start.local.substring(0, 10));
        assertEquals(12L, adds.get(1).proposalId);
        assertEquals("2027-06-02", adds.get(1).start.local.substring(0, 10));
        assertTrue(draft.omitted.stream().anyMatch(text -> text.startsWith("Garden")));
    }

    @Test
    @DisplayName("Preserved entries are kept and block their proposal from being scheduled twice")
    void preservedEntriesAreKept() {
        PlanContext ctx = context();
        ctx.items.add(item(10L, 11L, "2027-06-01T08:00", "2027-06-01T09:00"));
        PlanningViews.Plan plan = request("FULL", "BALANCED", null);
        plan.preserve = List.of(10L);

        PlanningViews.Draft draft = JavaPlanner.plan(ctx, plan);

        assertTrue(draft.changes.stream().anyMatch(change -> "KEEP".equals(change.kind) && change.itemId == 10L));
        List<PlanningViews.Change> adds = adds(draft);
        assertEquals(2, adds.size());
        assertFalse(adds.stream().anyMatch(change -> change.proposalId == 11L));
        assertEquals("2027-06-01T09:20", adds.get(0).start.local);
    }

    @Test
    @DisplayName("Without selected dates the planner explains why it cannot plan")
    void withoutDatesNothingIsPlanned() {
        PlanContext ctx = context();
        ctx.startDay = null;
        ctx.endDay = null;

        PlanningViews.Draft draft = JavaPlanner.plan(ctx, request("FULL", "BALANCED", null));

        assertTrue(draft.changes.isEmpty());
        assertEquals(1, draft.omitted.size());
    }
}
