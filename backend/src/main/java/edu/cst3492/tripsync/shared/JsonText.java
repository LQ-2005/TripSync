package edu.cst3492.tripsync.shared;

/**
 * Minimal JSON text builder for audit rows and stored snapshots. Values are escaped, so activity
 * names and notes cannot break the stored document.
 */
public final class JsonText {

    private JsonText() {
    }

    public static String object(String... pairs) {
        StringBuilder out = new StringBuilder("{");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (i > 0) {
                out.append(',');
            }
            out.append(quote(pairs[i])).append(':').append(value(pairs[i + 1]));
        }
        return out.append('}').toString();
    }

    public static String array(String... values) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(value(values[i]));
        }
        return out.append(']').toString();
    }

    private static String value(String raw) {
        if (raw == null) {
            return "null";
        }
        if (raw.startsWith("{") || raw.startsWith("[")) {
            return raw;
        }
        return quote(raw);
    }

    private static String quote(String raw) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
