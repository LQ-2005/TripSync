package edu.cst3492.tripsync.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Stored plans and model drafts may carry explicit JSON nulls; parsing must not throw. */
class PlanCodecTest {

    @Test
    void draftToleratesExplicitNullMembers() {
        String json = """
                {
                  "changes": [
                    {"kind":"ADD","itemId":null,"proposalId":2,"newActivity":null,
                     "start":{"cityId":6,"place":"Kyoto Station","local":"2027-05-01T09:00","zone":"Asia/Tokyo","offset":null},
                     "end":null,"reason":"best score"},
                    {"kind":"KEEP","itemId":5,"proposalId":null,"start":null,"end":null,"reason":null}
                  ],
                  "warnings": null,
                  "omitted": ["Hours Museum", null]
                }
                """;
        PlanningViews.Draft draft = PlanCodec.draftFromJson(json);

        assertEquals(2, draft.changes.size());
        PlanningViews.Change add = draft.changes.get(0);
        assertEquals("ADD", add.kind);
        assertNull(add.itemId);
        assertEquals(2L, add.proposalId);
        assertNull(add.newActivity);
        assertNotNull(add.start);
        assertEquals(6L, add.start.cityId);
        assertNull(add.start.offset);
        assertNull(add.end);
        PlanningViews.Change keep = draft.changes.get(1);
        assertEquals(5L, keep.itemId);
        assertNull(keep.proposalId);
        assertNull(keep.start);
        assertNull(keep.reason);
        assertEquals(1, draft.omitted.size());
        assertEquals("Hours Museum", draft.omitted.get(0));
    }

    @Test
    void draftToleratesNullArrays() {
        PlanningViews.Draft draft = PlanCodec.draftFromJson(
                "{\"changes\":null,\"warnings\":null,\"omitted\":null}");

        assertEquals(0, draft.changes.size());
        assertEquals(0, draft.warnings.size());
        assertEquals(0, draft.omitted.size());
    }

    @Test
    void planToleratesExplicitNullMembers() {
        String json = """
                {"mode":"FULL","source":"AGENT","instruction":"x","day":null,"itemIds":null,
                 "preserve":[5],"allowNew":null,"pace":"BALANCED","hours":null,
                 "maxPerDay":null,"breaks":null,"parentId":null}
                """;
        PlanningViews.Plan plan = PlanCodec.planFromJson(json);

        assertEquals("FULL", plan.mode);
        assertNull(plan.day);
        assertNull(plan.allowNew);
        assertNull(plan.maxPerDay);
        assertNull(plan.parentId);
        assertEquals(1, plan.preserve.size());
        assertEquals(5L, plan.preserve.get(0));
    }
}
