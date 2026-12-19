package tungnn.tutor.java.ai.chat;

import java.util.Objects;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.model.TextChatModel;

public record ConfiguredChat(TextChat chat, Integer maxConcurrency, boolean claude, String label) {
    public ConfiguredChat {
        Objects.requireNonNull(chat, "chat must not be null");
    }

    public ConfiguredChat(TextChat chat, Integer maxConcurrency, boolean claude) {
        this(chat, maxConcurrency, claude, null);
    }

    public static ConfiguredChat of(TextChat chat) {
        return new ConfiguredChat(chat, null, false);
    }

    public static ConfiguredChat of(TextChat chat, boolean claude) {
        return new ConfiguredChat(chat, null, claude);
    }

    public ConfiguredChat withAdvisors(Advisor... advisors) {
        // a chat that is not backed by an LlmClient is lifted onto one so that advisors can be attached to it
        var advised = chat instanceof LlmClientChat client
                ? client
                : new LlmClientChat(
                        LlmClientUtils.of(new TextChatModel(chat::chat), LlmProvider.CUSTOM_OPENAI));
        return new ConfiguredChat(advised.withAdvisors(advisors), maxConcurrency, claude, label);
    }
}
