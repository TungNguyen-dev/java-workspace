package tungnn.tutor.java.ai.model;

import java.util.HashMap;
import java.util.Map;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;

final class ClaudeCliRoundUsage {
    static final String PROP_ROUND = "claudeCliRound";

    private ClaudeCliRoundUsage() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    static ClaudeCliResult earlier(Prompt prompt) {
        var messages = prompt.getInstructions();
        ClaudeCliResult total = null;
        // only the rounds after the latest user message belong to the running tool loop
        for (int i = messages.size() - 1; i >= 0 && !(messages.get(i) instanceof UserMessage); i--) {
            if (messages.get(i) instanceof AssistantMessage message
                    && message.getMetadata().get(PROP_ROUND) instanceof Map<?, ?> round) {
                total = ClaudeCliResult.sum(fromProperties(round), total);
            }
        }
        return total;
    }

    static int countEarlier(Prompt prompt) {
        var messages = prompt.getInstructions();
        var count = 0;
        for (int i = messages.size() - 1; i >= 0 && !(messages.get(i) instanceof UserMessage); i--) {
            if (messages.get(i) instanceof AssistantMessage message
                    && message.getMetadata().get(PROP_ROUND) instanceof Map<?, ?>) {
                count++;
            }
        }
        return count;
    }

    static Map<String, Object> toProperties(ClaudeCliResult result) {
        var round = new HashMap<String, Object>();
        round.put(ChatMetadataKeys.COST_USD, result.costUsd());
        round.put("inputTokens", result.inputTokens());
        round.put("outputTokens", result.outputTokens());
        round.put(ChatMetadataKeys.THINKING_TOKENS, result.thinkingTokens());
        round.put(ChatMetadataKeys.CACHE_READ_TOKENS, result.cacheReadTokens());
        round.put("cacheCreationTokens", result.cacheCreationTokens());
        return round;
    }

    static ClaudeCliResult fromProperties(Map<?, ?> round) {
        return new ClaudeCliResult(
                null,
                null,
                round.get(ChatMetadataKeys.COST_USD) instanceof Number cost ? cost.doubleValue() : null,
                count(round, "inputTokens"),
                count(round, "outputTokens"),
                count(round, ChatMetadataKeys.THINKING_TOKENS),
                count(round, ChatMetadataKeys.CACHE_READ_TOKENS),
                count(round, "cacheCreationTokens"),
                0,
                null);
    }

    static long count(Map<?, ?> round, String key) {
        return round.get(key) instanceof Number value ? value.longValue() : 0L;
    }
}
