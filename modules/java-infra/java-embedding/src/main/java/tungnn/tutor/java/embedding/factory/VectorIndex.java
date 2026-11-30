package tungnn.tutor.java.embedding.factory;

import java.util.Objects;
import org.springframework.ai.vectorstore.VectorStore;

public record VectorIndex(VectorStore store, SourceCleaner cleaner) {
    public VectorIndex {
        Objects.requireNonNull(store, "store must not be null");
        Objects.requireNonNull(cleaner, "cleaner must not be null");
    }
}
