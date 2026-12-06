package tungnn.tutor.java.ai.chat;

import java.util.Objects;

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
}
