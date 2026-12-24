package edu.cst3492.tripsync.shared;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Opening hours as returned by the place service, stored on a proposal as a JSON array of weekday
 * descriptions such as "Monday: 9:00 AM – 5:00 PM". Unknown hours stay empty.
 */
public final class Hours {

    private Hours() {
    }

    public static String encode(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return null;
        }
        List<String> clean = new ArrayList<>();
        for (String line : lines) {
            if (line != null && !line.isBlank()) {
                clean.add(line.trim());
            }
        }
        if (clean.isEmpty()) {
            return null;
        }
        return JsonText.array(clean.toArray(String[]::new));
    }

    public static List<String> decode(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try (JsonReader reader = Json.createReader(new StringReader(raw))) {
            JsonArray array = reader.readArray();
            List<String> lines = new ArrayList<>();
            for (JsonValue value : array) {
                if (value.getValueType() == JsonValue.ValueType.STRING) {
                    lines.add(((JsonString) value).getString());
                }
            }
            return List.copyOf(lines);
        } catch (RuntimeException failure) {
            return List.of();
        }
    }
}
