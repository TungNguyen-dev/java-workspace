package tungnn.tutor.java.embedding.config;

import java.util.Locale;

public enum EmbeddingProvider {
    OLLAMA;

    public static EmbeddingProvider from(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Embedding provider must not be blank");
        }
        var normalized = name.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown embedding provider '%s'. Supported: %s"
                    .formatted(name, java.util.Arrays.toString(values())));
        }
    }
}
