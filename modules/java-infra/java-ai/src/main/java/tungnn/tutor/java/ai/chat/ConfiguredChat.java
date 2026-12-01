package tungnn.tutor.java.ai.chat;

import java.util.Objects;

public record ConfiguredChat(TextChat chat, Integer maxConcurrency, boolean claude, String label) {
    public ConfiguredChat {
        Objects.requireNonNull(chat, "chat must not be null");
    }
}
