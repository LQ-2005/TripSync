package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.geography.GeographyViews;
import edu.cst3492.tripsync.geography.PlacesService;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Views;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import java.util.List;

/**
 * The six read-only tools of the planning agent. They never write to the shared plan and never
 * publish. Each call counts against the budget of eight calls per job.
 */
public class AgentTools {

    public static final int MAX_CALLS = 8;

    private final PlanContext ctx;
    private final PlacesService places;
    private int calls;

    public AgentTools(PlanContext ctx, PlacesService places) {
        this.ctx = ctx;
        this.places = places;
    }

    public int calls() {
        return calls;
    }

    public String invoke(String tool, JsonObject args) {
        if (calls >= MAX_CALLS) {
            throw new AgentException("BUDGET_EXCEEDED", "The tool call budget is exhausted.");
        }
        calls++;
        JsonObject safe = args == null ? jakarta.json.Json.createObjectBuilder().build() : args;
        return switch (tool) {
            case "dateWindows" -> dateWindows();
            case "listPreferences" -> listPreferences();
            case "readSchedule" -> readSchedule();
            case "findPlaces" -> findPlaces(str(safe, "q"));
            case "estimateTransfer" -> estimateTransfer(safe);
            case "checkSchedule" -> checkSchedule();
            default -> "Unknown tool. Available tools: dateWindows, listPreferences, readSchedule, "
                    + "findPlaces, estimateTransfer, checkSchedule.";
        };
    }

    private String dateWindows() {
        StringBuilder out = new StringBuilder();
        out.append("Selected dates: ").append(ctx.startDay).append(" to ").append(ctx.endDay)
                .append(" (").append(ctx.days).append(" days, zone ").append(ctx.zone).append("). ");
        if (ctx.windowStart != null && ctx.windowEnd != null) {
            out.append("Candidate window: ").append(ctx.windowStart).append(" to ").append(ctx.windowEnd).append(".");
        }
        return out.toString();
    }

    private String listPreferences() {
        StringBuilder out = new StringBuilder("Proposals with preference scores:/n");
        for (PlanContext.ProposalInfo proposal : ctx.proposals) {
            out.append("- id=").append(proposal.id).append(" \"").append(proposal.name).append("\"")
                    .append(" category=").append(proposal.category)
                    .append(" cityId=").append(proposal.cityId)
                    .append(" duration=").append(proposal.durationMinutes).append("min")
                    .append(" period=").append(proposal.period)
                    .append(" score=").append(proposal.score == null ? "none" : Math.round(proposal.score))
                    .append(" grade=").append(proposal.grade == null ? "WAITING" : proposal.grade)
                    .append(" turnout=").append(Math.round(proposal.turnout * 100)).append("%")
                    .append(proposal.description == null || proposal.description.isBlank() ? ""
                            : " desc=\"" + shorten(proposal.description, 80) + "\"")
                    .append(proposal.link == null || proposal.link.isBlank() ? "" : " link=" + proposal.link)
                    .append(proposal.scheduled ? " scheduled" : "")
                    .append('\n');
        }
        return out.toString();
    }

    private String readSchedule() {
        StringBuilder out = new StringBuilder("Current itinerary:/n");
        for (PlanContext.ItemInfo item : ctx.items) {
            out.append("- itemId=").append(item.id).append(" proposalId=").append(item.proposalId)
                    .append(" \"").append(item.name).append("\" ")
                    .append(item.startLocal).append(" to ").append(item.endLocal)
                    .append(" zone=").append(item.startZone)
                    .append(" fromCity=").append(item.fromCity).append(" place=").append(item.fromPlace)
                    .append('\n');
        }
        if (ctx.items.isEmpty()) {
            out.append("(empty)\n");
        }
        return out.toString();
    }

    private String findPlaces(String query) {
        if (query == null || query.isBlank()) {
            return "Provide a search text in args.q.";
        }
        try {
            List<GeographyViews.Place> found = places.search(query);
            StringBuilder out = new StringBuilder();
            for (GeographyViews.Place place : found) {
                out.append("- ").append(place.name).append(" | ").append(place.address)
                        .append(" | placeId=").append(place.placeId)
                        .append(" | lat=").append(place.latitude).append(" lng=").append(place.longitude)
                        .append(place.hours == null || place.hours.isEmpty() ? ""
                                : " | hours=" + String.join(" ", place.hours))
                        .append(place.image == null || place.image.isBlank() ? "" : " | photo=yes")
                        .append('\n');
            }
            return out.length() == 0 ? "No places found." : out.toString();
        } catch (ApiException failure) {
            return "Place lookup unavailable: " + failure.getMessage();
        }
    }

    private String estimateTransfer(JsonObject args) {
        Long fromCity = number(args, "fromCityId");
        Long toCity = number(args, "toCityId");
        String fromPlace = str(args, "fromPlace");
        String toPlace = str(args, "toPlace");
        GeographyViews.Estimate estimate = places.estimate(ctx.tripId, fromCity, fromPlace, toCity, toPlace);
        return "minutes=" + estimate.minutes + " source=" + estimate.source + " manualCheck=" + estimate.manualCheck;
    }

    private String checkSchedule() {
        List<Views.Warning> warnings = PlanEvaluator.evaluate(ctx, List.of());
        if (warnings.isEmpty()) {
            return "No schedule warnings.";
        }
        StringBuilder out = new StringBuilder();
        for (Views.Warning warning : warnings) {
            out.append("- ").append(warning.level).append(' ').append(warning.id).append(": ")
                    .append(warning.message).append('\n');
        }
        return out.toString();
    }

    private static String shorten(String value, int max) {
        String clean = value.replace('\n', ' ').trim();
        return clean.length() <= max ? clean : clean.substring(0, max) + "…";
    }

    private static String str(JsonObject o, String key) {
        if (!o.containsKey(key)) {
            return null;
        }
        JsonValue value = o.get(key);
        return value.getValueType() == JsonValue.ValueType.STRING ? ((JsonString) value).getString() : null;
    }

    private static Long number(JsonObject o, String key) {
        if (!o.containsKey(key) || o.get(key).getValueType() != JsonValue.ValueType.NUMBER) {
            return null;
        }
        return ((JsonNumber) o.get(key)).longValue();
    }
}
