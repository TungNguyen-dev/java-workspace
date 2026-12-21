package tungnn.tutor.java.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.embedding.config.ChunkingProperties;
import tungnn.tutor.java.embedding.config.EmbeddingProperties;
import tungnn.tutor.java.embedding.config.VectorStoreProperties;
import tungnn.tutor.java.embedding.factory.EmbeddingModelUtils;
import tungnn.tutor.java.embedding.factory.VectorStoreUtils;
import tungnn.tutor.java.embedding.ingest.DocumentIngestor;
import tungnn.tutor.java.embedding.ingest.DocumentLoader;
import tungnn.tutor.java.embedding.search.SemanticSearch;

@EnabledIfEnvironmentVariable(named = "EMBEDDING_LIVE_TEST", matches = "true")
class EmbeddingLiveIT {
    @TempDir
    Path dir;

    @Test
    void shouldIngestAndSearchAgainstChromaAndOllama() throws Exception {
        var embeddingModel = EmbeddingModelUtils.create(EmbeddingProperties.fromEnv());
        var properties = VectorStoreProperties.fromEnv().withCollection("it-" + UUID.randomUUID());
        var index = VectorStoreUtils.create(properties, embeddingModel);
        Files.writeString(dir.resolve("java.txt"), "Maven and Gradle are build tools for Java projects.");
        Files.writeString(dir.resolve("food.txt"), "Pasta is cooked in boiling salted water.");
        var ingestor = new DocumentIngestor(index, new DocumentLoader(), ChunkingProperties.defaults());

        ingestor.ingest(dir);
        ingestor.ingest(dir);

        var hits = new SemanticSearch(index.store()).search("java build tool", 5, 0.0, null);
        assertThat(hits).hasSize(2);
        assertThat(hits.getFirst().source()).endsWith("java.txt");
    }
}
