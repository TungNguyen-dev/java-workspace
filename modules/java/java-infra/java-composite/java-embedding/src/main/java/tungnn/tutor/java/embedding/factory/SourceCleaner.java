package tungnn.tutor.java.embedding.factory;

@FunctionalInterface
public interface SourceCleaner {
    void deleteBySource(String source);
}
