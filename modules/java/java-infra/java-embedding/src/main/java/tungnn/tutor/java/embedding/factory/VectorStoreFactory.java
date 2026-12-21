package tungnn.tutor.java.embedding.factory;

import org.springframework.ai.embedding.EmbeddingModel;
import tungnn.tutor.java.embedding.config.VectorStoreProperties;

public interface VectorStoreFactory {
    VectorIndex create(VectorStoreProperties properties, EmbeddingModel embeddingModel);
}
