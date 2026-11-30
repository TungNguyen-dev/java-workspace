package tungnn.tutor.java.embedding.util;

import org.springframework.ai.embedding.EmbeddingModel;
import tungnn.tutor.java.embedding.config.VectorStoreProperties;
import tungnn.tutor.java.embedding.factory.ChromaVectorStoreFactory;
import tungnn.tutor.java.embedding.factory.VectorIndex;

public final class VectorStoreUtils {
    private VectorStoreUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static VectorIndex create(VectorStoreProperties properties, EmbeddingModel embeddingModel) {
        return switch (properties.type()) {
            case CHROMA -> new ChromaVectorStoreFactory().create(properties, embeddingModel);
        };
    }

    public static VectorIndex fromEnv(EmbeddingModel embeddingModel) {
        return create(VectorStoreProperties.fromEnv(), embeddingModel);
    }
}
