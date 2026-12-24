package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.Views;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A5 Java fallback planner. Deterministic and rule-based: it ranks existing proposals by their
 * preference score, keeps requested entries, fits durations, daily limits, breaks and the trip range,
 * and explains omissions. It never suggests new places and makes no claim of language understanding.
 * Both paths share the same preview, validation and human confirmation.
 */
public final class JavaPlanner {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private JavaPlanner() {
    }

    public static PlanningViews.Draft plan(PlanContext ctx, PlanningViews.Plan request) {
        PlanningViews.Draft draft = new PlanningViews.Draft();
        draft.changes = new ArrayList<>();
        draft.omitted = new ArrayList<>();
        draft.warnings = new ArrayList<>();
        if (ctx.startDay == null || ctx.endDay == null) {
            draft.omitted.add("No trip dates are selected yet.");
            return draft;
        }

        String mode = request.mode == null ? "FULL" : request.mode;
        List<LocalDate> scope = new ArrayList<>();
        if ("LOCAL".equals(mode)) {
            LocalDate day = parseDay(request.day, ctx);
            if (day == null) {
                draft.omitted.add("Choose a day inside the trip range for a local plan.");
                return draft;
            }
            scope.add(day);
        } else {
            for (LocalDate day = ctx.startDay; !day.isAfter(ctx.endDay); day = day.plusDays(1)) {
                scope.add(day);
            }
        }

        Set<Long> preserve = new HashSet<>();
        if (request.preserve != null) {
            preserve.addAll(request.preserve);
        }
        Set<LocalDate> scopeSet = new HashSet<>(scope);

        // Items outside the rebuilt scope stay untouched; preserved items in scope stay.
        Set<Long> keptProposalIds = new HashSet<>();
        List<PlanContext.ItemInfo> kept = new ArrayList<>();
        for (PlanContext.ItemInfo item : ctx.items) {
            LocalDate itemDay = item.startLocal.toLocalDate();
            boolean inScope = scopeSet.contains(itemDay);
            if (!inScope) {
                kept.add(item);
                keptProposalIds.add(item.proposalId);
                continue;
            }
            if ("BULK".equals(mode) || preserve.contains(item.id)) {
                kept.add(item);
                keptProposalIds.add(item.proposalId);
                draft.changes.add(keep(item));
            } else {
                PlanningViews.Change remove = new PlanningViews.Change();
                remove.kind = "REMOVE";
                remove.itemId = item.id;
                remove.proposalId = item.proposalId;
                remove.reason = "Rebuilt by the Java planner for the requested scope.";
                draft.changes.add(remove);
            }
        }

        int maxPerDay = request.maxPerDay == null ? paceMax(request.pace) : Math.max(1, request.maxPerDay);
        int breakMinutes = paceBreak(request.pace);
        LocalTime[] hours = parseHours(request.hours);

        List<PlanContext.ProposalInfo> candidates = new ArrayList<>();
        for (PlanContext.ProposalInfo proposal : ctx.proposals) {
            if (keptProposalIds.contains(proposal.id)) {
                continue;
            }
            if (ctx.city(proposal.cityId) == null) {
                draft.omitted.add(proposal.name + ": no trip city is set for this proposal.");
                continue;
            }
            candidates.add(proposal);
        }
        candidates.sort(Comparator
                .comparing((PlanContext.ProposalInfo p) -> p.score == null ? -1.0 : p.score)
                .reversed()
                .thenComparingLong(p -> p.id));

        Set<Long> used = new HashSet<>();
        for (LocalDate day : scope) {
            List<PlanContext.ItemInfo> dayItems = new ArrayList<>();
            for (PlanContext.ItemInfo item : kept) {
                if (item.startLocal.toLocalDate().equals(day)) {
                    dayItems.add(item);
                }
            }
            dayItems.sort(Comparator.comparing(item -> item.startLocal));
            int count = dayItems.size();
            LocalDateTime cursor = day.atTime(hours[0]);
            if (!dayItems.isEmpty()) {
                LocalDateTime lastEnd = dayItems.get(dayItems.size() - 1).endLocal;
                LocalDateTime afterBreak = lastEnd.plusMinutes(breakMinutes);
                if (afterBreak.isAfter(cursor)) {
                    cursor = afterBreak;
                }
            }
            LocalDateTime dayEnd = day.atTime(hours[1]);

            for (PlanContext.ProposalInfo proposal : candidates) {
                if (used.contains(proposal.id)) {
                    continue;
                }
                if (count >= maxPerDay) {
                    break;
                }
                LocalDateTime start = cursor;
                LocalDateTime end = start.plusMinutes(proposal.durationMinutes);
                if (end.isAfter(dayEnd)) {
                    continue;
                }
                PlanContext.CityInfo city = ctx.city(proposal.cityId);
                PlanningViews.Change add = new PlanningViews.Change();
                add.kind = "ADD";
                add.proposalId = proposal.id;
                add.start = point(proposal.cityId, proposal.location, start, city.zone);
                add.end = point(proposal.cityId, proposal.location, end, city.zone);
                add.reason = proposal.score == null
                        ? "Java rule-based planning: no votes yet, added after ranked proposals."
                        : "Java rule-based planning: preference score " + Math.round(proposal.score) + ".";
                draft.changes.add(add);
                used.add(proposal.id);
                count++;
                cursor = end.plusMinutes(breakMinutes);
            }
        }

        for (PlanContext.ProposalInfo proposal : candidates) {
            if (!used.contains(proposal.id)) {
                draft.omitted.add(proposal.name + ": no remaining room within the daily limit or opening hours.");
            }
        }
        return draft;
    }

    private static PlanningViews.Change keep(PlanContext.ItemInfo item) {
        PlanningViews.Change change = new PlanningViews.Change();
        change.kind = "KEEP";
        change.itemId = item.id;
        change.proposalId = item.proposalId;
        change.reason = "Preserved existing item.";
        return change;
    }

    private static Views.Point point(Long cityId, String place, LocalDateTime local, String zone) {
        Views.Point point = new Views.Point();
        point.cityId = cityId;
        point.place = place;
        point.local = Times.localMinutes(local);
        point.zone = zone;
        return point;
    }

    private static LocalDate parseDay(String raw, PlanContext ctx) {
        if (raw == null || raw.isBlank()) {
            return ctx.startDay;
        }
        try {
            LocalDate day = LocalDate.parse(raw.trim());
            if (day.isBefore(ctx.startDay) || day.isAfter(ctx.endDay)) {
                return null;
            }
            return day;
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static int paceMax(String pace) {
        if ("RELAXED".equalsIgnoreCase(pace)) {
            return 2;
        }
        if ("PACKED".equalsIgnoreCase(pace)) {
            return 4;
        }
        return 3;
    }

    private static int paceBreak(String pace) {
        if ("RELAXED".equalsIgnoreCase(pace)) {
            return 30;
        }
        if ("PACKED".equalsIgnoreCase(pace)) {
            return 10;
        }
        return 20;
    }

    private static LocalTime[] parseHours(String hours) {
        LocalTime start = LocalTime.of(9, 0);
        LocalTime end = LocalTime.of(18, 0);
        if (hours != null && hours.contains("-")) {
            String[] parts = hours.split("-", 2);
            try {
                LocalTime parsedStart = LocalTime.parse(parts[0].trim(), HH_MM);
                LocalTime parsedEnd = LocalTime.parse(parts[1].trim(), HH_MM);
                if (parsedEnd.isAfter(parsedStart)) {
                    start = parsedStart;
                    end = parsedEnd;
                }
            } catch (RuntimeException ignored) {
                // Keep the defaults.
            }
        }
        return new LocalTime[]{start, end};
    }
}
