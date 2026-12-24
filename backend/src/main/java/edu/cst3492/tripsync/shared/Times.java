package edu.cst3492.tripsync.shared;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Time helpers. Instants are stored as UTC wall times in DATETIME(6) columns and rendered with an
 * explicit offset; local endpoints keep their own wall time and region zone.
 */
public final class Times {

    private static final DateTimeFormatter LOCAL_MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private Times() {
    }

    public static LocalDateTime now(Clock clock) {
        return LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    public static LocalDate today(Clock clock, String zone) {
        return LocalDate.now(clock.withZone(ZoneId.of(zone)));
    }

    public static String iso(LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC).toString();
    }

    public static String localMinutes(LocalDateTime local) {
        return local == null ? null : local.format(LOCAL_MINUTES);
    }
}
