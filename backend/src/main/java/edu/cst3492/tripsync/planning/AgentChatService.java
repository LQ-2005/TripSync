package edu.cst3492.tripsync.planning;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;

/**
 * Simple contextual questions answered immediately in the private thread. The model receives a
 * compact snapshot of the trip and recent messages; it is never given a write tool, so a chat reply
 * cannot change the shared plan.
 */
@ApplicationScoped
public class AgentChatService {

    @Inject
    private PlanningService service;

    @Inject
    private AgentModel model;

    public PlanningViews.Message ask(long tripId, long accountId, PlanningViews.Chat chat) {
        if (chat == null) {
            throw edu.cst3492.tripsync.shared.ApiException.badRequest("INVALID_BODY", "Write a message.", null);
        }
        PlanningService.AskStart start = service.startAsk(tripId, accountId, chat.text);
        PlanContext ctx = service.context(tripId, accountId);
        List<PlanningViews.Message> history = service.thread(tripId, accountId);
        String reply;
        if (!model.available()) {
            reply = "The language model is not configured. Nothing was changed. You can still use the Java "
                    + "planner from the panel (source JAVA) or schedule activities manually.";
        } else {
            try {
                reply = model.complete(chatSystem(), chatPrompt(ctx, history, chat));
            } catch (AgentException failure) {
                reply = "The assistant is unavailable right now (" + failure.code()
                        + "). Nothing was changed; you can retry, use the Java planner or schedule manually.";
            }
        }
        return service.finishAsk(start.conversationId(), start.epoch(), reply);
    }

    private String chatSystem() {
        return "You are the TripSync planning assistant answering a member's question about their trip. "
                + "You are read-only and cannot change the plan. Be concise, explain using the given trip data, "
                + "and never claim that something was saved or applied. Reply in plain text.";
    }

    private String chatPrompt(PlanContext ctx, List<PlanningViews.Message> history, PlanningViews.Chat chat) {
        StringBuilder out = new StringBuilder();
        out.append("Trip dates: ").append(ctx.startDay).append(" to ").append(ctx.endDay)
                .append(" (").append(ctx.days).append(" days, zone ").append(ctx.zone).append(").\n");
        out.append("Cities: ");
        for (PlanContext.CityInfo city : ctx.cities) {
            out.append(city.name).append(" (").append(city.zone).append("), ");
        }
        out.append("\nProposals:\n");
        for (PlanContext.ProposalInfo proposal : ctx.proposals) {
            out.append("- #").append(proposal.id).append(' ').append(proposal.name)
                    .append(" duration=").append(proposal.durationMinutes).append("min")
                    .append(" score=").append(proposal.score == null ? "none" : Math.round(proposal.score))
                    .append(" grade=").append(proposal.grade == null ? "WAITING" : proposal.grade)
                    .append(proposal.scheduled ? " [scheduled]" : "").append('\n');
        }
        out.append("\nCurrent schedule:\n");
        for (PlanContext.ItemInfo item : ctx.items) {
            out.append("- item ").append(item.id).append(' ').append(item.name).append(' ')
                    .append(item.startLocal).append(" to ").append(item.endLocal).append('\n');
        }
        if (chat.day != null) {
            out.append("\nSelected day: ").append(chat.day).append('\n');
        }
        if (chat.itemId != null) {
            out.append("Selected item: ").append(chat.itemId).append('\n');
        }
        out.append("\nConversation so far:\n");
        int from = Math.max(0, history.size() - 12);
        for (int i = from; i < history.size(); i++) {
            PlanningViews.Message message = history.get(i);
            out.append(message.role).append(": ").append(message.content).append('\n');
        }
        out.append("\nAnswer the last user message.");
        return out.toString();
    }
}
