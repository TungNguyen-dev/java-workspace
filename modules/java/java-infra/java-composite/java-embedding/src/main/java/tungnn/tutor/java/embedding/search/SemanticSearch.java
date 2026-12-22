package tungnn.tutor.java.embedding.search;

import java.util.List;
import java.util.Objects;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import tungnn.tutor.java.foundation.string.StringUtils;

public final class SemanticSearch {
    public static final int DEFAULT_TOP_K = 5;

    private final VectorStore vectorStore;

    public SemanticSearch(VectorStore vectorStore) {
        this.vectorStore = Objects.requireNonNull(vectorStore, "vectorStore must not be null");
    }

    public List<SearchHit> search(String query) {
        return search(query, DEFAULT_TOP_K, 0.0, null);
    }

    public List<SearchHit> search(String query, int topK, double similarityThreshold, String filter) {
        if (StringUtils.isBlank(query)) {
            throw new IllegalArgumentException("query must not be blank");
        }
        var builder = SearchRequest.builder().query(query).topK(topK).similarityThreshold(similarityThreshold);
        if (StringUtils.isNotBlank(filter)) {
            builder.filterExpression(filter);
        }
        return vectorStore.similaritySearch(builder.build()).stream()
                .map(SearchHit::from)
                .toList();
    }
}
