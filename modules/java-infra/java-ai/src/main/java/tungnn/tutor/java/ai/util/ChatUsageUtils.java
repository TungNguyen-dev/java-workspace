package tungnn.tutor.java.ai.util;

import java.util.stream.Collectors;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import tungnn.tutor.java.ai.chat.ChatReply;

public final class ChatUsageUtils {

    public static final String META_COST_USD = "costUsd";
    public static final String META_THINKING_TOKENS = "thinkingTokens";
    public static final String META_CACHE_READ_TOKENS = "cacheReadTokens";

    private ChatUsageUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static ChatReply replyOf(ChatResponse response) {
        if (response == null) {
            return ChatReply.withoutUsage(null);
        }
        var generation = response.getResult();
        var text = generation == null || generation.getOutput() == null
                ? null
                : generation.getOutput().getText();
        var metadata = response.getMetadata();
        var usage = metadata == null ? null : metadata.getUsage();
        return withUsage(text, usage, metadata).withDetails(finishReasonOf(generation), reasoningOf(generation));
    }

    private static FinishReasonCategory finishReasonOf(Generation generation) {
        if (generation == null || generation.getMetadata() == null) {
            return null;
        }
        var category = generation.getMetadata().getFinishReasonCategory();
        return category == FinishReasonCategory.UNSPECIFIED ? null : category;
    }

    private static String reasoningOf(Generation generation) {
        if (generation == null || !(generation.getOutput() instanceof AssistantMessage message)) {
            return null;
        }
        var reasoning = message.getReasoning().stream()
                .map(ReasoningPart::text)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n"));
        return reasoning.isEmpty() ? null : reasoning;
    }

    private static ChatReply withUsage(String text, Usage usage, ChatResponseMetadata metadata) {
        if (usage == null) {
            return ChatReply.withoutUsage(text);
        }
        var prompt = usage.getPromptTokens();
        var completion = usage.getCompletionTokens();
        if ((prompt == null || prompt == 0) && (completion == null || completion == 0)) {
            return ChatReply.withoutUsage(text);
        }
        var cacheRead = usage.getCacheReadInputTokens() != null
                ? orZero(usage.getCacheReadInputTokens())
                : (meta(metadata, META_CACHE_READ_TOKENS) instanceof Number n ? n.longValue() : 0L);
        // Spring AI already includes cache read/write tokens in the prompt tokens of every provider
        var input = orZero(prompt);
        return new ChatReply(
                text,
                Math.max(input, cacheRead),
                cacheRead,
                completion == null ? null : completion.longValue(),
                meta(metadata, META_THINKING_TOKENS) instanceof Number n ? Long.valueOf(n.longValue()) : null,
                meta(metadata, META_COST_USD) instanceof Number n ? Double.valueOf(n.doubleValue()) : null);
    }

    private static Object meta(ChatResponseMetadata metadata, String key) {
        return metadata == null ? null : metadata.get(key);
    }

    private static long orZero(Number value) {
        return value == null ? 0 : value.longValue();
    }
}
