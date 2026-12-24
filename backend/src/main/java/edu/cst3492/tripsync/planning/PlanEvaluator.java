package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.itinerary.ScheduleValidator;
import edu.cst3492.tripsync.itinerary.TimePointResolver;
import edu.cst3492.tripsync.proposal.ProposalCategory;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Views;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Evaluates a candidate draft against the current schedule with the same A3 rules as manual edits.
 * Pure: used for previews, warnings and the blocking check before applying.
 */
public final class PlanEvaluator {

    private PlanEvaluator() {
    }

    public static List<Views.Warning> evaluate(PlanContext ctx, List<PlanningViews.Change> changes) {
        Set<Long> removed = new HashSet<>();
        Set<Long> moved = new HashSet<>();
        for (PlanningViews.Change change : changes) {
            if ("REMOVE".equals(change.kind) && change.itemId != null) {
                removed.add(change.itemId);
            }
            if ("MOVE".equals(change.kind) && change.itemId != null) {
                moved.add(change.itemId);
            }
        }

        List<ScheduleValidator.Entry> entries = new ArrayList<>();
        Map<Long, ScheduleValidator.Entry> byItem = new HashMap<>();
        for (PlanContext.ItemInfo item : ctx.items) {
            if (removed.contains(item.id) || moved.contains(item.id)) {
                continue;
            }
            PlanContext.ProposalInfo proposal = ctx.proposal(item.proposalId);
            ScheduleValidator.Entry entry = new ScheduleValidator.Entry(
                    item.id, item.proposalId, category(item.category),
                    item.startUtc, item.endUtc, item.startLocal, item.endLocal,
                    item.fromCity, item.fromPlace,
                    coords(proposal, item.fromPlace, true), coords(proposal, item.fromPlace, false),
                    item.toCity, item.toPlace,
                    coords(proposal, item.toPlace, true), coords(proposal, item.toPlace, false),
                    proposal == null ? List.of() : proposal.hours);
            entries.add(entry);
            byItem.put(item.id, entry);
        }

        List<Views.Warning> problems = new ArrayList<>();
        for (PlanningViews.Change change : changes) {
            if (!"ADD".equals(change.kind) && !"MOVE".equals(change.kind)) {
                continue;
            }
            if (change.start == null || change.end == null) {
                problems.add(error("DRAFT-" + change.kind, "A change is missing its start or end time."));
                continue;
            }
            ProposalCategory proposalCategory;
            BigDecimal latitude = null;
            BigDecimal longitude = null;
            String proposalLocation = null;
            List<String> proposalHours = List.of();
            if (change.proposalId != null && ctx.proposal(change.proposalId) != null) {
                PlanContext.ProposalInfo info = ctx.proposal(change.proposalId);
                proposalCategory = category(info.category);
                latitude = info.latitude;
                longitude = info.longitude;
                proposalLocation = info.location;
                proposalHours = info.hours == null ? List.of() : info.hours;
            } else if (change.newActivity != null) {
                proposalCategory = category(change.newActivity.category);
                latitude = change.newActivity.latitude == null ? null : BigDecimal.valueOf(change.newActivity.latitude);
                longitude = change.newActivity.longitude == null ? null : BigDecimal.valueOf(change.newActivity.longitude);
                proposalLocation = change.newActivity.location;
                proposalHours = change.newActivity.hours == null ? List.of() : change.newActivity.hours;
            } else {
                problems.add(error("DRAFT-" + change.kind, "A change refers to an unknown proposal."));
                continue;
            }
            try {
                TimePointResolver.Resolved start = TimePointResolver.resolve(
                        LocalDateTime.parse(change.start.local), change.start.zone, change.start.offset, "start.local");
                TimePointResolver.Resolved end = TimePointResolver.resolve(
                        LocalDateTime.parse(change.end.local), change.end.zone, change.end.offset, "end.local");
                Long itemId = change.itemId;
                ScheduleValidator.Entry entry = new ScheduleValidator.Entry(
                        itemId, change.proposalId, proposalCategory,
                        start.utc(), end.utc(), start.local(), end.local(),
                        change.start.cityId, change.start.place,
                        coordinate(proposalLocation, change.start.place, latitude),
                        coordinate(proposalLocation, change.start.place, longitude),
                        change.end.cityId, change.end.place,
                        coordinate(proposalLocation, change.end.place, latitude),
                        coordinate(proposalLocation, change.end.place, longitude),
                        proposalHours);
                entries.add(entry);
                if (itemId != null) {
                    byItem.put(itemId, entry);
                }
            } catch (ApiException failure) {
                problems.add(error("DRAFT-TIME", failure.getMessage()));
            } catch (RuntimeException failure) {
                problems.add(error("DRAFT-TIME", "A change has an invalid local time."));
            }
        }

        List<Views.Warning> warnings = new ArrayList<>(problems);
        List<ScheduleValidator.Warning> all = new ArrayList<>(ScheduleValidator.validate(entries, ctx.startDay, ctx.endDay));
        all.addAll(ScheduleValidator.suggestions(entries, ctx.startDay, ctx.endDay));
        for (ScheduleValidator.Warning warning : all) {
            Views.Warning view = new Views.Warning();
            view.id = warning.id();
            view.level = warning.level();
            view.message = warning.message();
            view.itemIds = warning.itemIds();
            warnings.add(view);
        }
        return warnings;
    }

    private static BigDecimal coordinate(String proposalLocation, String place, BigDecimal value) {
        if (value == null || proposalLocation == null || place == null) {
            return null;
        }
        return proposalLocation.trim().equalsIgnoreCase(place.trim()) ? value : null;
    }

    private static BigDecimal coords(PlanContext.ProposalInfo proposal, String place, boolean latitude) {
        if (proposal == null) {
            return null;
        }
        return coordinate(proposal.location, place, latitude ? proposal.latitude : proposal.longitude);
    }

    private static ProposalCategory category(String raw) {
        if (raw == null) {
            return ProposalCategory.OTHER;
        }
        try {
            return ProposalCategory.valueOf(raw);
        } catch (IllegalArgumentException failure) {
            return ProposalCategory.OTHER;
        }
    }

    private static Views.Warning error(String id, String message) {
        Views.Warning warning = new Views.Warning();
        warning.id = id;
        warning.level = ScheduleValidator.LEVEL_ERROR;
        warning.message = message;
        warning.itemIds = List.of();
        return warning;
    }
}
