package tungnn.tutor.java.embedding.factory;

import org.springframework.ai.embedding.EmbeddingModel;
import tungnn.tutor.java.embedding.config.EmbeddingProperties;

public interface EmbeddingModelFactory {
    EmbeddingModel create(EmbeddingProperties properties);
}
