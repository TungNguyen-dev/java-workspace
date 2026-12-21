package tungnn.tutor.java.ai.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.model.TextChatModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

public record ConfiguredChat(
        TextChat chat, Integer maxConcurrency, boolean claude, String label, List<Evictable> evictables) {
    public ConfiguredChat {
        Objects.requireNonNull(chat, "chat must not be null");
        evictables = evictables == null ? List.of() : List.copyOf(evictables);
    }

    public ConfiguredChat(TextChat chat, Integer maxConcurrency, boolean claude, String label) {
        this(chat, maxConcurrency, claude, label, List.of());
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
        var evictable = new ArrayList<>(evictables);
        for (var advisor : advisors) {
            if (advisor instanceof Evictable e) {
                evictable.add(e);
            }
        }
        return new ConfiguredChat(advised.withAdvisors(advisors), maxConcurrency, claude, label, evictable);
    }

    public void evict(String system, String user) {
        evictables.forEach(e -> e.evict(system, user));
    }
}
