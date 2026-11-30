package tungnn.tutor.java.embedding.util;

import org.springframework.ai.embedding.EmbeddingModel;
import tungnn.tutor.java.embedding.config.EmbeddingProperties;
import tungnn.tutor.java.embedding.factory.OllamaEmbeddingModelFactory;

public final class EmbeddingModelUtils {
    private EmbeddingModelUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static EmbeddingModel create(EmbeddingProperties properties) {
        return switch (properties.provider()) {
            case OLLAMA -> new OllamaEmbeddingModelFactory().create(properties);
        };
    }

    public static EmbeddingModel fromEnv() {
        return create(EmbeddingProperties.fromEnv());
    }
}
