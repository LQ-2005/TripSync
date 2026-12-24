package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.shared.Views;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonArrayBuilder;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/** JSON-P codec for stored plan requests, candidate payloads and dependencies. */
public final class PlanCodec {

    private PlanCodec() {
    }

    // ---------- Plan request ----------

    public static String planToJson(PlanningViews.Plan plan) {
        JsonObjectBuilder b = Json.createObjectBuilder();
        put(b, "mode", plan.mode);
        put(b, "source", plan.source);
        put(b, "instruction", plan.instruction);
        put(b, "day", plan.day);
        putLongs(b, "itemIds", plan.itemIds);
        putLongs(b, "preserve", plan.preserve);
        if (plan.allowNew != null) {
            b.add("allowNew", plan.allowNew);
        }
        put(b, "pace", plan.pace);
        put(b, "hours", plan.hours);
        if (plan.maxPerDay != null) {
            b.add("maxPerDay", plan.maxPerDay);
        }
        if (plan.breaks != null) {
            JsonArrayBuilder arr = Json.createArrayBuilder();
            for (String value : plan.breaks) {
                arr.add(value == null ? "" : value);
            }
            b.add("breaks", arr);
        }
        if (plan.parentId != null) {
            b.add("parentId", plan.parentId);
        }
        return b.build().toString();
    }

    public static PlanningViews.Plan planFromJson(String json) {
        PlanningViews.Plan plan = new PlanningViews.Plan();
        if (json == null || json.isBlank()) {
            return plan;
        }
        try (JsonReader reader = Json.createReader(new StringReader(json))) {
            JsonObject o = reader.readObject();
            plan.mode = str(o, "mode");
            plan.source = str(o, "source");
            plan.instruction = str(o, "instruction");
            plan.day = str(o, "day");
            plan.itemIds = longs(o, "itemIds");
            plan.preserve = longs(o, "preserve");
            if (o.get("allowNew") != null && o.get("allowNew").getValueType() == JsonValue.ValueType.TRUE) {
                plan.allowNew = Boolean.TRUE;
            } else if (o.get("allowNew") != null && o.get("allowNew").getValueType() == JsonValue.ValueType.FALSE) {
                plan.allowNew = Boolean.FALSE;
            }
            plan.pace = str(o, "pace");
            plan.hours = str(o, "hours");
            Long maxPerDay = number(o, "maxPerDay");
            if (maxPerDay != null) {
                plan.maxPerDay = maxPerDay.intValue();
            }
            JsonArray breakRows = array(o, "breaks");
            if (breakRows != null) {
                plan.breaks = new ArrayList<>();
                for (JsonValue value : breakRows) {
                    plan.breaks.add(value.toString().replace("\"", ""));
                }
            }
            plan.parentId = number(o, "parentId");
        }
        return plan;
    }

    // ---------- Draft payload ----------

    public static String draftToJson(PlanningViews.Draft draft) {
        JsonObjectBuilder root = Json.createObjectBuilder();
        JsonArrayBuilder changes = Json.createArrayBuilder();
        for (PlanningViews.Change change : draft.changes == null ? List.<PlanningViews.Change>of() : draft.changes) {
            JsonObjectBuilder c = Json.createObjectBuilder();
            put(c, "kind", change.kind);
            if (change.itemId != null) {
                c.add("itemId", change.itemId);
            }
            if (change.proposalId != null) {
                c.add("proposalId", change.proposalId);
            }
            if (change.newActivity != null) {
                c.add("newActivity", activityToJson(change.newActivity));
            }
            if (change.start != null) {
                c.add("start", pointToJson(change.start));
            }
            if (change.end != null) {
                c.add("end", pointToJson(change.end));
            }
            put(c, "reason", change.reason);
            changes.add(c);
        }
        root.add("changes", changes);
        JsonArrayBuilder warnings = Json.createArrayBuilder();
        for (Views.Warning warning : draft.warnings == null ? List.<Views.Warning>of() : draft.warnings) {
            JsonObjectBuilder w = Json.createObjectBuilder();
            put(w, "id", warning.id);
            put(w, "level", warning.level);
            put(w, "message", warning.message);
            JsonArrayBuilder ids = Json.createArrayBuilder();
            if (warning.itemIds != null) {
                for (Long id : warning.itemIds) {
                    ids.add(id);
                }
            }
            w.add("itemIds", ids);
            warnings.add(w);
        }
        root.add("warnings", warnings);
        JsonArrayBuilder omitted = Json.createArrayBuilder();
        for (String item : draft.omitted == null ? List.<String>of() : draft.omitted) {
            omitted.add(item == null ? "" : item);
        }
        root.add("omitted", omitted);
        return root.build().toString();
    }

    public static PlanningViews.Draft draftFromJson(String json) {
        PlanningViews.Draft draft = new PlanningViews.Draft();
        draft.changes = new ArrayList<>();
        draft.warnings = new ArrayList<>();
        draft.omitted = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return draft;
        }
        try (JsonReader reader = Json.createReader(new StringReader(json))) {
            JsonObject o = reader.readObject();
            JsonArray changeRows = array(o, "changes");
            if (changeRows != null) {
                for (JsonValue value : changeRows) {
                    if (value.getValueType() != JsonValue.ValueType.OBJECT) {
                        continue;
                    }
                    JsonObject c = value.asJsonObject();
                    PlanningViews.Change change = new PlanningViews.Change();
                    change.kind = str(c, "kind");
                    change.itemId = number(c, "itemId");
                    change.proposalId = number(c, "proposalId");
                    JsonObject activity = object(c, "newActivity");
                    if (activity != null) {
                        change.newActivity = activityFromJson(activity);
                    }
                    JsonObject start = object(c, "start");
                    if (start != null) {
                        change.start = pointFromJson(start);
                    }
                    JsonObject end = object(c, "end");
                    if (end != null) {
                        change.end = pointFromJson(end);
                    }
                    change.reason = str(c, "reason");
                    draft.changes.add(change);
                }
            }
            JsonArray warningRows = array(o, "warnings");
            if (warningRows != null) {
                for (JsonValue value : warningRows) {
                    if (value.getValueType() != JsonValue.ValueType.OBJECT) {
                        continue;
                    }
                    JsonObject w = value.asJsonObject();
                    Views.Warning warning = new Views.Warning();
                    warning.id = str(w, "id");
                    warning.level = str(w, "level");
                    warning.message = str(w, "message");
                    warning.itemIds = longs(w, "itemIds");
                    draft.warnings.add(warning);
                }
            }
            JsonArray omittedRows = array(o, "omitted");
            if (omittedRows != null) {
                for (JsonValue value : omittedRows) {
                    if (value.getValueType() != JsonValue.ValueType.NULL) {
                        draft.omitted.add(value.toString().replace("\"", ""));
                    }
                }
            }
        }
        return draft;
    }

    // ---------- Dependencies ----------

    public static String dependenciesToJson(long planVersion, long rosterRev, long ballotRev, String scope, String day) {
        JsonObjectBuilder b = Json.createObjectBuilder();
        b.add("planVersion", planVersion);
        b.add("rosterRev", rosterRev);
        b.add("ballotRev", ballotRev);
        put(b, "scope", scope);
        put(b, "day", day);
        return b.build().toString();
    }

    public static long[] dependenciesFromJson(String json) {
        long[] values = new long[]{0, 0, 0};
        if (json == null || json.isBlank()) {
            return values;
        }
        try (JsonReader reader = Json.createReader(new StringReader(json))) {
            JsonObject o = reader.readObject();
            if (o.containsKey("planVersion")) {
                values[0] = o.getJsonNumber("planVersion").longValue();
            }
            if (o.containsKey("rosterRev")) {
                values[1] = o.getJsonNumber("rosterRev").longValue();
            }
            if (o.containsKey("ballotRev")) {
                values[2] = o.getJsonNumber("ballotRev").longValue();
            }
        }
        return values;
    }

    // ---------- helpers ----------

    private static JsonObjectBuilder pointToJson(Views.Point point) {
        JsonObjectBuilder b = Json.createObjectBuilder();
        if (point.cityId != null) {
            b.add("cityId", point.cityId);
        }
        put(b, "place", point.place);
        put(b, "local", point.local);
        put(b, "zone", point.zone);
        put(b, "offset", point.offset);
        return b;
    }

    private static Views.Point pointFromJson(JsonObject o) {
        Views.Point point = new Views.Point();
        point.cityId = number(o, "cityId");
        point.place = str(o, "place");
        point.local = str(o, "local");
        point.zone = str(o, "zone");
        point.offset = str(o, "offset");
        return point;
    }

    private static JsonObjectBuilder activityToJson(Views.ProposalInput input) {
        JsonObjectBuilder b = Json.createObjectBuilder();
        put(b, "name", input.name);
        put(b, "category", input.category);
        if (input.cityId != null) {
            b.add("cityId", input.cityId);
        }
        put(b, "location", input.location);
        if (input.durationMinutes != null) {
            b.add("durationMinutes", input.durationMinutes);
        }
        put(b, "placeId", input.placeId);
        if (input.coverId != null) {
            b.add("coverId", input.coverId);
        }
        put(b, "description", input.description);
        put(b, "link", input.link);
        put(b, "period", input.period);
        if (input.latitude != null) {
            b.add("latitude", input.latitude);
        }
        if (input.longitude != null) {
            b.add("longitude", input.longitude);
        }
        if (input.hours != null && !input.hours.isEmpty()) {
            JsonArrayBuilder hours = Json.createArrayBuilder();
            for (String line : input.hours) {
                if (line != null) {
                    hours.add(line);
                }
            }
            b.add("hours", hours);
        }
        return b;
    }

    private static Views.ProposalInput activityFromJson(JsonObject o) {
        Views.ProposalInput input = new Views.ProposalInput();
        input.name = str(o, "name");
        input.category = str(o, "category");
        input.cityId = number(o, "cityId");
        input.location = str(o, "location");
        Long durationMinutes = number(o, "durationMinutes");
        if (durationMinutes != null) {
            input.durationMinutes = durationMinutes.intValue();
        }
        input.placeId = str(o, "placeId");
        input.coverId = number(o, "coverId");
        input.description = str(o, "description");
        input.link = str(o, "link");
        input.period = str(o, "period");
        if (o.get("latitude") != null && o.get("latitude").getValueType() == JsonValue.ValueType.NUMBER) {
            input.latitude = o.getJsonNumber("latitude").doubleValue();
        }
        if (o.get("longitude") != null && o.get("longitude").getValueType() == JsonValue.ValueType.NUMBER) {
            input.longitude = o.getJsonNumber("longitude").doubleValue();
        }
        JsonArray hoursRows = array(o, "hours");
        if (hoursRows != null) {
            input.hours = new ArrayList<>();
            for (JsonValue value : hoursRows) {
                if (value.getValueType() == JsonValue.ValueType.STRING) {
                    input.hours.add(((JsonString) value).getString());
                }
            }
        }
        return input;
    }

    private static void put(JsonObjectBuilder b, String key, String value) {
        if (value == null) {
            b.addNull(key);
        } else {
            b.add(key, value);
        }
    }

    private static void putLongs(JsonObjectBuilder b, String key, List<Long> values) {
        if (values == null) {
            return;
        }
        JsonArrayBuilder arr = Json.createArrayBuilder();
        for (Long value : values) {
            if (value != null) {
                arr.add(value);
            }
        }
        b.add(key, arr);
    }

    private static String str(JsonObject o, String key) {
        if (!o.containsKey(key) || o.get(key).getValueType() == JsonValue.ValueType.NULL) {
            return null;
        }
        JsonValue value = o.get(key);
        if (value.getValueType() == JsonValue.ValueType.STRING) {
            return ((JsonString) value).getString();
        }
        return value.toString();
    }

    /** Reads a numeric member; missing or JSON null yields null instead of throwing. */
    private static Long number(JsonObject o, String key) {
        JsonValue value = o.get(key);
        if (value != null && value.getValueType() == JsonValue.ValueType.NUMBER) {
            return o.getJsonNumber(key).longValue();
        }
        return null;
    }

    /** Reads an object member; missing or JSON null yields null instead of throwing. */
    private static JsonObject object(JsonObject o, String key) {
        JsonValue value = o.get(key);
        if (value != null && value.getValueType() == JsonValue.ValueType.OBJECT) {
            return o.getJsonObject(key);
        }
        return null;
    }

    /** Reads an array member; missing or JSON null yields null instead of throwing. */
    private static JsonArray array(JsonObject o, String key) {
        JsonValue value = o.get(key);
        if (value != null && value.getValueType() == JsonValue.ValueType.ARRAY) {
            return o.getJsonArray(key);
        }
        return null;
    }

    private static List<Long> longs(JsonObject o, String key) {
        List<Long> result = new ArrayList<>();
        JsonArray arr = array(o, key);
        if (arr != null) {
            for (JsonValue value : arr) {
                if (value.getValueType() == JsonValue.ValueType.NUMBER) {
                    result.add(((jakarta.json.JsonNumber) value).longValue());
                }
            }
        }
        return result;
    }
}
