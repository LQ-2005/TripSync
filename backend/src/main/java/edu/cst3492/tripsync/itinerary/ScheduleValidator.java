package edu.cst3492.tripsync.itinerary;

import edu.cst3492.tripsync.geography.TransferEstimator;
import edu.cst3492.tripsync.proposal.ProposalCategory;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A3 schedule validation.
 *
 * <p>Three levels: ERROR blocks saving, applying and publishing; WARNING needs an explicit
 * acknowledgement; SUGGESTION is advisory. Manual edits and planning output use the same rules.
 * Only accommodation is exempt from the ordinary overlap check, and every entry is still checked for
 * range and duration. Touching end to start is allowed.
 */
public final class ScheduleValidator {

    public static final String LEVEL_ERROR = "ERROR";
    public static final String LEVEL_WARNING = "WARNING";
    public static final String LEVEL_SUGGESTION = "SUGGESTION";

    public record Warning(String id, String level, String message, List<Long> itemIds) {
    }

    /**
     * One scheduled entry with its endpoints already resolved to UTC.
     */
    public record Entry(Long itemId, Long proposalId, ProposalCategory category,
                        LocalDateTime startUtc, LocalDateTime endUtc,
                        LocalDateTime startLocal, LocalDateTime endLocal,
                        Long fromCity, String fromPlace, BigDecimal fromLat, BigDecimal fromLon,
                        Long toCity, String toPlace, BigDecimal toLat, BigDecimal toLon,
                        List<String> hours) {

        public boolean spansMidnight() {
            return !startLocal.toLocalDate().equals(endLocal.toLocalDate());
        }

        public boolean exemptFromOverlap() {
            return category == ProposalCategory.ACCOMMODATION;
        }
    }

    private ScheduleValidator() {
    }

    public static List<Warning> validate(List<Entry> entries, LocalDate tripStart, LocalDate tripEnd) {
        List<Warning> warnings = new ArrayList<>();
        Map<Entry, String> keys = keysOf(entries);

        for (Entry entry : entries) {
            String key = keys.get(entry);
            if (!entry.endUtc().isAfter(entry.startUtc())) {
                warnings.add(new Warning("DURATION-" + key, LEVEL_ERROR,
                        "The end time must be after the start time.", ids(entry)));
                continue;
            }
            if (tripStart != null && tripEnd != null) {
                LocalDate first = entry.startLocal().toLocalDate();
                LocalDate last = entry.endLocal().toLocalDate();
                if (first.isBefore(tripStart) || last.isAfter(tripEnd)) {
                    warnings.add(new Warning("RANGE-" + key, LEVEL_ERROR,
                            "The activity falls outside the trip dates.", ids(entry)));
                }
            }
            if (entry.spansMidnight() && !allowsMidnight(entry.category())) {
                warnings.add(new Warning("CROSS_NIGHT-" + key, LEVEL_ERROR,
                        "Only accommodation, transport and other activities may span midnight.", ids(entry)));
            }
        }

        List<Entry> overlapping = entries.stream()
                .filter(entry -> !entry.exemptFromOverlap())
                .sorted(Comparator.comparing(Entry::startUtc))
                .toList();

        Entry latest = null;
        for (Entry entry : overlapping) {
            if (latest != null && entry.startUtc().isBefore(latest.endUtc())) {
                List<Long> involved = new ArrayList<>();
                addId(involved, latest.itemId());
                addId(involved, entry.itemId());
                warnings.add(new Warning("OVERLAP-" + keys.get(entry), LEVEL_ERROR,
                        "The activity overlaps another scheduled activity.", List.copyOf(involved)));
            }
            if (latest == null || entry.endUtc().isAfter(latest.endUtc())) {
                latest = entry;
            }
        }

        warnings.addAll(duplicates(entries, keys));
        warnings.addAll(transfers(overlapping, keys));
        warnings.addAll(openingHours(entries, keys));
        return List.copyOf(warnings);
    }

    /**
     * Stable per-entry key. Saved items use their item id; draft items without an id get a
     * positional key so two new entries never share one warning id (which would make the
     * acknowledgement checkboxes move together).
     */
    private static Map<Entry, String> keysOf(List<Entry> entries) {
        Map<Entry, String> keys = new IdentityHashMap<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            keys.put(entry, entry.itemId() == null ? "new" + (i + 1) : entry.itemId().toString());
        }
        return keys;
    }

    private static boolean allowsMidnight(ProposalCategory category) {
        return category == ProposalCategory.ACCOMMODATION
                || category == ProposalCategory.TRANSPORTATION
                || category == ProposalCategory.OTHER;
    }

    private static List<Warning> duplicates(List<Entry> entries, Map<Entry, String> keys) {
        List<Warning> warnings = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            for (int j = i + 1; j < entries.size(); j++) {
                Entry first = entries.get(i);
                Entry second = entries.get(j);
                if (first.proposalId() != null && first.proposalId().equals(second.proposalId())
                        && first.startLocal().toLocalDate().equals(second.startLocal().toLocalDate())) {
                    List<Long> involved = new ArrayList<>();
                    addId(involved, first.itemId());
                    addId(involved, second.itemId());
                    // A proposal repeated 3+ times on one day creates one warning per pair; the
                    // pair keys keep every acknowledgement checkbox independent.
                    warnings.add(new Warning(
                            "DUPLICATE-" + first.proposalId() + "-" + keys.get(first) + "-" + keys.get(second),
                            LEVEL_WARNING,
                            "The same proposal is scheduled twice on one day.", List.copyOf(involved)));
                }
            }
        }
        return warnings;
    }

    private static List<Warning> transfers(List<Entry> ordered, Map<Entry, String> keys) {
        List<Warning> warnings = new ArrayList<>();
        for (int i = 1; i < ordered.size(); i++) {
            Entry previous = ordered.get(i - 1);
            Entry next = ordered.get(i);
            if (next.startUtc().isBefore(previous.endUtc())) {
                continue; // Overlaps already block saving. A negative transfer interval is meaningless.
            }
            TransferEstimator.Estimate estimate = TransferEstimator.estimate(
                    previous.toPlace(), previous.toCity(), previous.toLat(), previous.toLon(),
                    next.fromPlace(), next.fromCity(), next.fromLat(), next.fromLon());

            List<Long> involved = new ArrayList<>();
            addId(involved, previous.itemId());
            addId(involved, next.itemId());

            if (estimate.minutes() == null) {
                warnings.add(new Warning("TRANSFER_UNKNOWN-" + keys.get(next), LEVEL_WARNING,
                        "The transfer time between these places is unknown; please verify manually.",
                        List.copyOf(involved)));
                continue;
            }
            long gap = Duration.between(previous.endUtc(), next.startUtc()).toMinutes();
            if (gap < estimate.minutes()) {
                String message = estimate.manualCheck()
                        ? "At least " + estimate.minutes() + " minutes are needed between different cities; "
                                + "please verify the transfer."
                        : "Only " + gap + " minutes are left for a transfer that needs about "
                                + estimate.minutes() + " minutes.";
                warnings.add(new Warning("TRANSFER-" + keys.get(next), LEVEL_WARNING, message, List.copyOf(involved)));
            }
        }
        return warnings;
    }

    /** Advisory SUGGESTION level: empty days and dense days. Never blocks or needs acknowledgement. */
    public static List<Warning> suggestions(List<Entry> entries, LocalDate tripStart, LocalDate tripEnd) {
        List<Warning> warnings = new ArrayList<>();
        if (tripStart == null || tripEnd == null) {
            return warnings;
        }
        java.util.Map<LocalDate, Integer> perDay = new java.util.HashMap<>();
        for (Entry entry : entries) {
            perDay.merge(entry.startLocal().toLocalDate(), 1, Integer::sum);
        }
        for (LocalDate day = tripStart; !day.isAfter(tripEnd); day = day.plusDays(1)) {
            int count = perDay.getOrDefault(day, 0);
            if (count == 0) {
                warnings.add(new Warning("EMPTY_DAY-" + day, LEVEL_SUGGESTION,
                        "No activities are planned on " + day + ".", List.of()));
            } else if (count >= 4) {
                warnings.add(new Warning("DENSE_DAY-" + day, LEVEL_SUGGESTION,
                        day + " has " + count + " activities; consider spreading them out.", List.of()));
            }
        }
        return warnings;
    }

    /**
     * Warning when a known opening-hours line says the place is closed or does not cover the slot.
     * Unknown hours, unparseable lines and places without hours never produce a warning (BR-21).
     */
    private static List<Warning> openingHours(List<Entry> entries, Map<Entry, String> keys) {
        List<Warning> warnings = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.hours() == null || entry.hours().isEmpty()) {
                continue;
            }
            if (entry.category() == ProposalCategory.ACCOMMODATION
                    || entry.category() == ProposalCategory.TRANSPORTATION) {
                continue;
            }
            Boolean open = covers(entry.hours(), entry.startLocal(), entry.endLocal());
            if (Boolean.FALSE.equals(open)) {
                warnings.add(new Warning("HOURS-" + keys.get(entry), LEVEL_WARNING,
                        "The activity is scheduled outside the known opening hours.", ids(entry)));
            }
        }
        return warnings;
    }

    private static Boolean covers(List<String> hours, LocalDateTime start, LocalDateTime end) {
        LocalDate startDay = start.toLocalDate();
        LocalTime startTime = start.toLocalTime();
        LocalDate endDay = end.toLocalDate();
        LocalTime endTime = end.toLocalTime();
        if (!endDay.isAfter(startDay)) {
            return openInterval(hours, startDay, startTime, endTime);
        }
        Boolean firstDay = openInterval(hours, startDay, startTime, LocalTime.of(23, 59, 59));
        Boolean secondDay = openInterval(hours, endDay, LocalTime.MIN, endTime);
        if (Boolean.FALSE.equals(firstDay) || Boolean.FALSE.equals(secondDay)) {
            return Boolean.FALSE;
        }
        if (firstDay == null || secondDay == null) {
            return null;
        }
        return Boolean.TRUE;
    }

    private static Boolean openInterval(List<String> hours, LocalDate day, LocalTime from, LocalTime to) {
        String content = lineFor(hours, day.getDayOfWeek());
        if (content == null) {
            return null;
        }
        String lower = content.toLowerCase(Locale.ENGLISH);
        if (lower.contains("closed")) {
            return Boolean.FALSE;
        }
        if (lower.contains("24 hours") || lower.contains("open 24")) {
            return Boolean.TRUE;
        }
        List<LocalTime[]> ranges = new ArrayList<>();
        for (String part : content.split(",")) {
            String[] bounds = part.trim().split("\\s*[\u2013\u2014-]\\s*");
            if (bounds.length != 2) {
                return null;
            }
            LocalTime open = parseTime(bounds[0]);
            LocalTime close = parseTime(bounds[1]);
            if (open == null || close == null) {
                return null;
            }
            ranges.add(new LocalTime[]{open, close});
        }
        if (ranges.isEmpty()) {
            return null;
        }
        for (LocalTime[] range : ranges) {
            if (!from.isBefore(range[0]) && !to.isAfter(range[1])) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    private static String lineFor(List<String> hours, DayOfWeek day) {
        String name = day.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        for (String line : hours) {
            if (line == null) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String label = line.substring(0, colon).trim();
            if (label.equalsIgnoreCase(name)) {
                return line.substring(colon + 1).trim();
            }
        }
        return null;
    }

    private static final DateTimeFormatter[] TIME_FORMATS = {
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("H", Locale.ENGLISH)
    };

    private static LocalTime parseTime(String raw) {
        String text = raw.trim().replace('\u00a0', ' ').replaceAll("\\s+", " ");
        for (DateTimeFormatter format : TIME_FORMATS) {
            try {
                return LocalTime.parse(text.toUpperCase(Locale.ENGLISH), format);
            } catch (RuntimeException ignored) {
                // Try the next accepted format.
            }
        }
        return null;
    }

    public static boolean hasErrors(List<Warning> warnings) {
        return warnings.stream().anyMatch(warning -> LEVEL_ERROR.equals(warning.level()));
    }

    private static List<Long> ids(Entry entry) {
        List<Long> involved = new ArrayList<>();
        addId(involved, entry.itemId());
        return List.copyOf(involved);
    }

    private static void addId(List<Long> target, Long id) {
        if (id != null) {
            target.add(id);
        }
    }
}
