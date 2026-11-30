package tungnn.tutor.java.embedding.config;

import java.util.Arrays;
import java.util.Locale;

public enum VectorStoreType {
    CHROMA;

    public static VectorStoreType from(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Vector store type must not be blank");
        }
        var normalized = name.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(t -> t.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown vector store '%s'. Supported: %s".formatted(name, Arrays.toString(values()))));
    }
}
