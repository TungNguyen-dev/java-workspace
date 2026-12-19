package tungnn.tutor.java.ai.chat.model;

import org.springframework.ai.chat.metadata.FinishReasonCategory;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;

public record ChatReply(
        String text,
        Long inputTokens,
        Long cacheReadTokens,
        Long outputTokens,
        Long thinkingTokens,
        Double costUsd,
        FinishReasonCategory finishReason,
        String reasoning) {

    public ChatReply(
            String text,
            Long inputTokens,
            Long cacheReadTokens,
            Long outputTokens,
            Long thinkingTokens,
            Double costUsd) {
        this(text, inputTokens, cacheReadTokens, outputTokens, thinkingTokens, costUsd, null, null);
    }

    public static ChatReply withoutUsage(String text) {
        return new ChatReply(text, null, null, null, null, null);
    }

    public static ChatReply ofClaudeCli(ClaudeCliResult result) {
        return ofClaudeCli(result, result == null ? null : result.costUsd());
    }

    public static ChatReply ofClaudeCli(ClaudeCliResult result, Double costUsd) {
        if (result == null) {
            return withoutUsage(null);
        }
        return new ChatReply(
                result.text(),
                result.inputTokens() + result.cacheReadTokens() + result.cacheCreationTokens(),
                result.cacheReadTokens(),
                result.outputTokens(),
                result.thinkingTokens(),
                costUsd);
    }

    public ChatReply withDetails(FinishReasonCategory finishReason, String reasoning) {
        return new ChatReply(
                text, inputTokens, cacheReadTokens, outputTokens, thinkingTokens, costUsd, finishReason, reasoning);
    }

    public boolean hasTokens() {
        return inputTokens != null || outputTokens != null;
    }

    public boolean truncated() {
        return finishReason == FinishReasonCategory.TRUNCATED;
    }

    public boolean filtered() {
        return finishReason == FinishReasonCategory.FILTERED;
    }
}
