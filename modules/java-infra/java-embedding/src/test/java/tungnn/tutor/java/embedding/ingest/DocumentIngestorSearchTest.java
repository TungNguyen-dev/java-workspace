package tungnn.tutor.java.embedding.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import tungnn.tutor.java.embedding.config.ChunkingProperties;
import tungnn.tutor.java.embedding.factory.VectorIndex;
import tungnn.tutor.java.embedding.search.SemanticSearch;
import tungnn.tutor.java.embedding.support.FakeEmbeddingModel;

class DocumentIngestorSearchTest {
    @TempDir
    Path dir;

    private VectorIndex index;
    private DocumentIngestor ingestor;

    @BeforeEach
    void setUp() {
        var store = SimpleVectorStore.builder(new FakeEmbeddingModel()).build();
        index = new VectorIndex(store, source -> {});
        ingestor = new DocumentIngestor(index, new DocumentLoader(), ChunkingProperties.defaults());
    }

    @Test
    void shouldIngestDirectoryAndFindRelevantFile() throws Exception {
        Files.writeString(dir.resolve("cooking.txt"), "Boil the pasta in salted water and add tomato sauce.");
        Files.writeString(dir.resolve("java.txt"), "Gradle and Maven are build tools for the JVM and Java projects.");
        Files.writeString(dir.resolve("image.png"), "binary");

        var result = ingestor.ingest(dir);

        assertThat(result.files()).isEqualTo(2);
        assertThat(result.skipped()).isEqualTo(1);
        var hits = new SemanticSearch(index.store()).search("which build tools for java", 1, 0.0, null);
        assertThat(hits).hasSize(1);
        assertThat(hits.getFirst().source()).endsWith("java.txt");
    }

    @Test
    void shouldCallCleanerBeforeReingestingAFile() throws Exception {
        var cleaned = new java.util.ArrayList<String>();
        var tracking = new VectorIndex(index.store(), cleaned::add);
        var file = Files.writeString(dir.resolve("a.txt"), "some content to embed here");

        new DocumentIngestor(tracking, new DocumentLoader(), ChunkingProperties.defaults()).ingest(file);

        assertThat(cleaned).containsExactly(DocumentLoader.sourceOf(file));
    }
}
