package tungnn.tutor.java.ai.client;

import java.util.HashMap;
import java.util.Map;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.chat.ChatUsageUtils;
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
                total = add(fromProperties(round), total);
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
        round.put(ChatUsageUtils.META_COST_USD, result.costUsd());
        round.put("inputTokens", result.inputTokens());
        round.put("outputTokens", result.outputTokens());
        round.put(ChatUsageUtils.META_THINKING_TOKENS, result.thinkingTokens());
        round.put(ChatUsageUtils.META_CACHE_READ_TOKENS, result.cacheReadTokens());
        round.put("cacheCreationTokens", result.cacheCreationTokens());
        return round;
    }

    static ClaudeCliResult fromProperties(Map<?, ?> round) {
        return new ClaudeCliResult(
                null,
                null,
                round.get(ChatUsageUtils.META_COST_USD) instanceof Number cost ? cost.doubleValue() : null,
                count(round, "inputTokens"),
                count(round, "outputTokens"),
                count(round, ChatUsageUtils.META_THINKING_TOKENS),
                count(round, ChatUsageUtils.META_CACHE_READ_TOKENS),
                count(round, "cacheCreationTokens"),
                0,
                null);
    }

    static long count(Map<?, ?> round, String key) {
        return round.get(key) instanceof Number value ? value.longValue() : 0L;
    }

    static ClaudeCliResult add(ClaudeCliResult latest, ClaudeCliResult earlier) {
        if (latest == null || earlier == null) {
            return latest == null ? earlier : latest;
        }
        var cost = latest.costUsd() == null ? earlier.costUsd() : latest.costUsd();
        if (latest.costUsd() != null && earlier.costUsd() != null) {
            cost = Double.valueOf(latest.costUsd() + earlier.costUsd());
        }
        return new ClaudeCliResult(
                latest.text(),
                latest.stopReason(),
                cost,
                latest.inputTokens() + earlier.inputTokens(),
                latest.outputTokens() + earlier.outputTokens(),
                latest.thinkingTokens() + earlier.thinkingTokens(),
                latest.cacheReadTokens() + earlier.cacheReadTokens(),
                latest.cacheCreationTokens() + earlier.cacheCreationTokens(),
                latest.permissionDenials(),
                latest.structuredOutput());
    }
}
