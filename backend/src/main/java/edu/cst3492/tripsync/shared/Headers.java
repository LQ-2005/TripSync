package edu.cst3492.tripsync.shared;

/**
 * Header helpers for the concurrency and idempotency markers of the contract.
 */
public final class Headers {

    private Headers() {
    }

    /** Parses a quoted entity version from If-Match. */
    public static long version(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw ApiException.badRequest("VERSION_REQUIRED", "Provide the If-Match header.", "If-Match");
        }
        String raw = ifMatch.trim();
        if (raw.startsWith("W/")) {
            raw = raw.substring(2);
        }
        raw = raw.replace("\"", "").trim();
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException failure) {
            throw ApiException.badRequest("INVALID_VERSION", "Provide a quoted version.", "If-Match");
        }
    }

    public static String required(String value, String header) {
        if (value == null || value.isBlank()) {
            throw ApiException.badRequest("HEADER_REQUIRED", "Provide the " + header + " header.", header);
        }
        return value.trim();
    }

    /** Quoted resource revision for the ETag response header. */
    public static String etag(long version) {
        return "\"" + version + "\"";
    }
}
