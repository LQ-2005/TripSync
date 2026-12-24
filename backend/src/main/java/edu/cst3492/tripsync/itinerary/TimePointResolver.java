package edu.cst3492.tripsync.itinerary;

import edu.cst3492.tripsync.shared.ApiException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Resolves a local wall time in a region zone to the real instant (Q2).
 *
 * <p>A local time that does not exist is rejected. A local time that occurs twice requires an explicit
 * offset, so an activity or a transfer never shifts by an hour without the member noticing.
 */
public final class TimePointResolver {

    public record Resolved(LocalDateTime local, String zone, LocalDateTime utc, boolean exact) {

        public Resolved(LocalDateTime local, String zone, LocalDateTime utc) {
            this(local, zone, utc, true);
        }
    }

    private TimePointResolver() {
    }

    public static Resolved resolve(LocalDateTime local, String zone, String offset, String field) {
        if (local == null) {
            throw ApiException.unprocessable("INVALID_TIME", "Provide a local date and time.", field);
        }
        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(zone);
        } catch (Exception failure) {
            throw ApiException.unprocessable("INVALID_ZONE", "Provide an IANA time zone.", field);
        }

        List<ZoneOffset> valid = zoneId.getRules().getValidOffsets(local);
        if (valid.isEmpty()) {
            throw ApiException.unprocessable("LOCAL_TIME_NOT_FOUND",
                    "This local time does not exist in the selected zone; choose another time.", field);
        }

        ZoneOffset chosen = valid.get(0);
        if (valid.size() > 1) {
            if (offset == null || offset.isBlank()) {
                throw ApiException.unprocessable("AMBIGUOUS_LOCAL_TIME",
                        "This local time occurs twice; choose the offset.", field);
            }
            chosen = parseOffset(offset, valid, field);
        } else if (offset != null && !offset.isBlank()) {
            chosen = parseOffset(offset, valid, field);
        }

        LocalDateTime utc = LocalDateTime.ofInstant(local.toInstant(chosen), ZoneOffset.UTC);
        return new Resolved(local, zone, utc);
    }

    private static ZoneOffset parseOffset(String offset, List<ZoneOffset> valid, String field) {
        ZoneOffset requested;
        try {
            requested = ZoneOffset.of(offset.trim());
        } catch (Exception failure) {
            throw ApiException.unprocessable("INVALID_OFFSET", "Provide an offset such as +09:00.", field);
        }
        if (!valid.contains(requested)) {
            throw ApiException.unprocessable("INVALID_OFFSET",
                    "The offset does not match this local time.", field);
        }
        return requested;
    }

    /**
     * Resolution used when an existing entry is moved by a date shift. The wall time is kept; a
     * daylight saving edge is reported through {@code exact} so the caller can warn.
     */
    public static Resolved resolveKeepingWallTime(LocalDateTime local, String zone) {
        ZoneId zoneId = ZoneId.of(zone);
        List<ZoneOffset> valid = zoneId.getRules().getValidOffsets(local);
        ZoneOffset offset = valid.isEmpty() ? zoneId.getRules().getOffset(local) : valid.get(0);
        LocalDateTime utc = LocalDateTime.ofInstant(local.toInstant(offset), ZoneOffset.UTC);
        return new Resolved(local, zone, utc, valid.size() == 1);
    }
}
