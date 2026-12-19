package tungnn.tutor.java.embedding.factory;

import java.util.List;
import java.util.Map;
import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.ai.embedding.EmbeddingModel;
import tungnn.tutor.java.ai.chat.model.factory.HttpUtils;
import tungnn.tutor.java.embedding.config.VectorStoreProperties;
import tungnn.tutor.java.embedding.ingest.DocumentLoader;

public final class ChromaVectorStoreFactory implements VectorStoreFactory {
    @Override
    public VectorIndex create(VectorStoreProperties properties, EmbeddingModel embeddingModel) {
        var api = ChromaApi.builder()
                .baseUrl(properties.baseUrl())
                .restClientBuilder(HttpUtils.restClientBuilder(properties.timeout()))
                .build();
        var store = ChromaVectorStore.builder(api, embeddingModel)
                .tenantName(properties.tenant())
                .databaseName(properties.database())
                .collectionName(properties.collection())
                .initializeSchema(properties.initializeSchema())
                .build();
        try {
            store.afterPropertiesSet();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot initialize Chroma collection " + properties.collection(), e);
        }
        // ChromaVectorStore does not support delete(Filter.Expression), so stale chunks go through the REST API
        SourceCleaner cleaner = source -> {
            var collection = api.getCollection(properties.tenant(), properties.database(), properties.collection());
            api.deleteEmbeddings(
                    properties.tenant(),
                    properties.database(),
                    collection.id(),
                    new ChromaApi.DeleteEmbeddingsRequest(List.of(), Map.of(DocumentLoader.SOURCE, source)));
        };
        return new VectorIndex(store, cleaner);
    }
}
