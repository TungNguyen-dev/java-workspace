package tungnn.tutor.java.embedding.factory;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import tungnn.tutor.java.ai.util.HttpUtils;
import tungnn.tutor.java.embedding.config.EmbeddingProperties;

public final class OllamaEmbeddingModelFactory implements EmbeddingModelFactory {
    @Override
    public EmbeddingModel create(EmbeddingProperties properties) {
        var api = OllamaApi.builder()
                .baseUrl(properties.baseUrl())
                .restClientBuilder(HttpUtils.restClientBuilder(properties.timeout()))
                .build();
        var options = OllamaEmbeddingOptions.builder()
                .model(properties.model())
                .dimensions(properties.dimensions())
                .build();
        return OllamaEmbeddingModel.builder()
                .ollamaApi(api)
                .options(options)
                .build();
    }
}
