package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.shared.Views;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Model driven planning loop. The model may call the six read-only tools at most eight times and has
 * one correction attempt; the whole run stops at the ninety second deadline. The result is only a
 * draft: Java rechecks it and a member confirms before any shared write.
 */
public final class AgentEngine {

    public static final int MAX_CORRECTIONS = 1;
    public static final long DEADLINE_MILLIS = 90_000L;

    private AgentEngine() {
    }

    public static PlanningViews.Draft run(PlanContext ctx, PlanningViews.Plan request, AgentModel model,
                                          AgentTools tools) {
        if (!model.available()) {
            throw new AgentException("MODEL_UNAVAILABLE",
                    "No language model endpoint is configured; use the Java planner or retry later.");
        }
        long deadline = System.currentTimeMillis() + DEADLINE_MILLIS;
        String system = systemPrompt();
        String transcript = initialPrompt(ctx, request);
        int corrections = 0;

        while (true) {
            if (System.currentTimeMillis() > deadline) {
                throw new AgentException("TIMEOUT", "The planning request exceeded 90 seconds.");
            }
            String reply = model.complete(system, transcript);
            JsonObject parsed = parseJson(reply);
            if (parsed == null) {
                if (corrections >= MAX_CORRECTIONS) {
                    throw new AgentException("INVALID_OUTPUT", "The model did not return valid JSON.");
                }
                corrections++;
                transcript += "\n\nYour previous reply was not valid JSON. Reply with a single JSON object only.";
                continue;
            }
            if (parsed.get("tool") != null && parsed.get("tool").getValueType() == JsonValue.ValueType.STRING) {
                String tool = parsed.getString("tool", "");
                JsonObject args = parsed.containsKey("args") && parsed.get("args").getValueType()
                        == JsonValue.ValueType.OBJECT ? parsed.getJsonObject("args") : null;
                if (tools.calls() >= AgentTools.MAX_CALLS) {
                    throw new AgentException("BUDGET_EXCEEDED",
                            "The planning request needed more than 8 tool calls.");
                }
                String result;
                try {
                    result = tools.invoke(tool, args);
                } catch (AgentException failure) {
                    throw failure;
                } catch (RuntimeException failure) {
                    result = "Tool failed: " + failure.getMessage();
                }
                transcript += "\n\nAssistant called tool " + tool + ". Result:\n" + result
                        + "\n\nContinue. Call another tool or return {\"final\":{...}}.";
                continue;
            }
            if (parsed.get("final") != null && parsed.get("final").getValueType() == JsonValue.ValueType.OBJECT) {
                JsonObject finalObject = parsed.getJsonObject("final");
                PlanningViews.Draft draft = PlanCodec.draftFromJson(finalObject.toString());
                List<Views.Warning> warnings = PlanEvaluator.evaluate(ctx, draft.changes);
                draft.warnings = warnings;
                List<String> errors = warnings.stream()
                        .filter(warning -> "ERROR".equals(warning.level))
                        .map(warning -> warning.id + ": " + warning.message)
                        .toList();
                if (!errors.isEmpty() && corrections < MAX_CORRECTIONS) {
                    corrections++;
                    transcript += "\n\nYour draft has blocking errors:\n- " + String.join("\n- ", errors)
                            + "\nRepair the draft and return {\"final\":{...}} with the same rules.";
                    continue;
                }
                return draft;
            }
            if (corrections >= MAX_CORRECTIONS) {
                throw new AgentException("INVALID_OUTPUT",
                        "The model reply contained neither a tool call nor a final draft.");
            }
            corrections++;
            transcript += "\n\nReply with either {\"tool\":\"...\",\"args\":{...}} or {\"final\":{...}} only.";
        }
    }

    private static JsonObject parseJson(String reply) {
        if (reply == null) {
            return null;
        }
        String text = reply.trim();
        if (text.startsWith("```")) {
            int first = text.indexOf('\n');
            int last = text.lastIndexOf("```");
            if (first > 0 && last > first) {
                text = text.substring(first + 1, last).trim();
            }
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try (JsonReader reader = Json.createReader(new StringReader(text.substring(start, end + 1)))) {
            return reader.readObject();
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static String systemPrompt() {
        return """
                You are the TripSync planning assistant. You plan a shared trip itinerary for a group.
                You are read-only: you never save, apply or publish anything. A member reviews and confirms
                every change after Java rechecks it.

                Tools (read only):
                - dateWindows {} : selected dates and candidate window
                - listPreferences {} : proposals with preference scores and participation
                - readSchedule {} : current itinerary items
                - findPlaces {"q":"..."} : look up places (may be unavailable)
                - estimateTransfer {"fromCityId":1,"fromPlace":"...","toCityId":1,"toPlace":"..."} : transfer estimate
                - checkSchedule {} : current schedule warnings

                Reply with exactly one JSON object per turn:
                - to call a tool: {"tool":"listPreferences","args":{}}
                - to finish: {"final":{"changes":[{"kind":"ADD|MOVE|REMOVE|KEEP","itemId":null,"proposalId":1,
                  "newActivity":null,"start":{"cityId":1,"place":"...","local":"2026-12-24T09:00","zone":"Asia/Tokyo"},
                  "end":{...},"reason":"..."}],"omitted":["..."]}}
                When an ADD change has no existing proposalId, newActivity is required and must contain
                name, category (SIGHTSEEING|FOOD|SHOPPING|ENTERTAINMENT|ACCOMMODATION|TRANSPORTATION|OTHER),
                cityId, location and durationMinutes. Make newActivity rich: also include a short
                description (1-2 sentences about the place and why it fits this group),
                period (exactly one of MORNING, NOON, AFTERNOON, EVENING, NIGHT, ANY; omit if unclear)
                and link (an official or map page when you know it). Never invent coverId, coordinates or
                opening hours: Java fills those from findPlaces after your draft. Prefer proposalId over newActivity.

                Rules:
                - Prefer existing proposals. Only create newActivity objects when allowNew is true; label reasons.
                - Respect the requested scope (FULL all days, LOCAL one day, BULK additions only).
                - Keep items listed in preserve. Use KEEP for unchanged items, REMOVE for dropped ones, MOVE for time changes.
                - Local times use yyyy-MM-ddTHH:mm in the city zone. Never overlap unless accommodation.
                - At most 8 tool calls. Explain choices and omissions in reason/omitted.
                """;
    }

    private static String initialPrompt(PlanContext ctx, PlanningViews.Plan request) {
        StringBuilder out = new StringBuilder();
        out.append("Trip ").append(ctx.tripId).append(": ").append(ctx.startDay).append(" to ")
                .append(ctx.endDay).append(" (").append(ctx.days).append(" days, zone ").append(ctx.zone)
                .append(").\nCities: ");
        for (PlanContext.CityInfo city : ctx.cities) {
            out.append(city.id).append('=').append(city.name).append(" (").append(city.zone).append("), ");
        }
        out.append("\nRequest: mode=").append(request.mode).append(" source=").append(request.source)
                .append(" instruction=\"").append(request.instruction == null ? "" : request.instruction).append("\"");
        if (request.day != null) {
            out.append(" day=").append(request.day);
        }
        if (request.preserve != null && !request.preserve.isEmpty()) {
            out.append(" preserve=").append(request.preserve);
        }
        out.append(" allowNew=").append(Boolean.TRUE.equals(request.allowNew));
        if (request.pace != null) {
            out.append(" pace=").append(request.pace);
        }
        if (request.hours != null) {
            out.append(" hours=").append(request.hours);
        }
        if (request.maxPerDay != null) {
            out.append(" maxPerDay=").append(request.maxPerDay);
        }
        out.append("\n\nProposals:\n");
        for (PlanContext.ProposalInfo proposal : ctx.proposals) {
            out.append("- id=").append(proposal.id).append(" \"").append(proposal.name).append("\" category=")
                    .append(proposal.category).append(" cityId=").append(proposal.cityId)
                    .append(" location=\"").append(proposal.location).append("\" duration=")
                    .append(proposal.durationMinutes).append(" period=").append(proposal.period)
                    .append(" score=").append(proposal.score == null ? "none" : Math.round(proposal.score))
                    .append(" grade=").append(proposal.grade == null ? "WAITING" : proposal.grade)
                    .append(proposal.description == null || proposal.description.isBlank() ? ""
                            : " desc=\"" + shorten(proposal.description, 80) + "\"")
                    .append(proposal.link == null || proposal.link.isBlank() ? "" : " link=" + proposal.link)
                    .append(proposal.scheduled ? " scheduled" : "").append('\n');
        }
        out.append("\nCurrent itinerary:\n");
        for (PlanContext.ItemInfo item : ctx.items) {
            out.append("- itemId=").append(item.id).append(" proposalId=").append(item.proposalId)
                    .append(" \"").append(item.name).append("\" ").append(item.startLocal).append(" to ")
                    .append(item.endLocal).append(" zone=").append(item.startZone).append('\n');
        }
        out.append("\nStart by calling tools if needed, then return the final draft.");
        return out.toString();
    }

    private static String shorten(String value, int max) {
        String clean = value.replace('\n', ' ').trim();
        return clean.length() <= max ? clean : clean.substring(0, max) + "…";
    }
}
