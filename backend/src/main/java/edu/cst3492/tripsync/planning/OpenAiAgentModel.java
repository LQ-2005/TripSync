package edu.cst3492.tripsync.planning;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Duration;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * LangChain4j adapter for an OpenAI compatible chat endpoint. The base URL, model name and key are
 * external configuration; without them the agent is reported as unavailable and jobs fail cleanly
 * with MODEL_UNAVAILABLE, leaving the Java planner as the supported fallback.
 *
 * <p>The values are read on demand so that an environment variable defined as the empty string
 * counts as "not configured" instead of failing injection.
 */
@ApplicationScoped
public class OpenAiAgentModel implements AgentModel {

    private volatile ChatModel model;

    private static String setting(String name) {
        return ConfigProvider.getConfig().getOptionalValue(name, String.class)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .orElse("");
    }

    @Override
    public boolean available() {
        return !setting("tripsync.llm.base-url").isEmpty() && !setting("tripsync.llm.model").isEmpty();
    }

    @Override
    public String complete(String system, String user) {
        if (!available()) {
            throw new AgentException("MODEL_UNAVAILABLE", "No language model endpoint is configured.");
        }
        try {
            String reply = model().chat(SystemMessage.from(system), UserMessage.from(user)).aiMessage().text();
            if (reply == null || reply.isBlank()) {
                throw new AgentException("MODEL_EMPTY", "The model returned an empty response.");
            }
            return reply;
        } catch (AgentException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new AgentException("MODEL_ERROR", "The model call failed.");
        }
    }

    private ChatModel model() {
        ChatModel current = model;
        if (current == null) {
            synchronized (this) {
                current = model;
                if (current == null) {
                    String apiKey = setting("tripsync.llm.api-key");
                    current = OpenAiChatModel.builder()
                            .baseUrl(setting("tripsync.llm.base-url"))
                            .apiKey(apiKey.isEmpty() ? "not-needed" : apiKey)
                            .modelName(setting("tripsync.llm.model"))
                            .timeout(Duration.ofSeconds(60))
                            .maxRetries(0)
                            .build();
                    model = current;
                }
            }
        }
        return current;
    }
}
