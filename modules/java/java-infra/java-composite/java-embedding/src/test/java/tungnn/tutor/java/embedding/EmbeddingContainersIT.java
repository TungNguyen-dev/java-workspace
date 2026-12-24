package tungnn.tutor.java.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tungnn.tutor.java.embedding.config.ChunkingProperties;
import tungnn.tutor.java.embedding.config.EmbeddingProperties;
import tungnn.tutor.java.embedding.config.VectorStoreProperties;
import tungnn.tutor.java.embedding.factory.EmbeddingModelUtils;
import tungnn.tutor.java.embedding.factory.VectorStoreUtils;
import tungnn.tutor.java.embedding.ingest.DocumentIngestor;
import tungnn.tutor.java.embedding.ingest.DocumentLoader;
import tungnn.tutor.java.embedding.search.SemanticSearch;

@Testcontainers
class EmbeddingContainersIT {
    private static final String EMBEDDING_MODEL = EmbeddingProperties.DEFAULT_MODEL;

    @Container
    static GenericContainer<?> chroma = new GenericContainer<>("chromadb/chroma:1.0.15")
            .withExposedPorts(8000)
            .withEnv("ANONYMIZED_TELEMETRY", "FALSE")
            .waitingFor(Wait.forHttp("/api/v2/heartbeat").forStatusCode(200))
            .withStartupTimeout(Duration.ofMinutes(2));

    @Container
    static GenericContainer<?> ollama = new GenericContainer<>("ollama/ollama:0.40.19")
            .withExposedPorts(11434)
            .waitingFor(Wait.forHttp("/").forStatusCode(200))
            .withStartupTimeout(Duration.ofMinutes(2));

    @TempDir
    Path dir;

    @Test
    void shouldIngestAndSearchAgainstChromaAndOllama() throws Exception {
        var pull = ollama.execInContainer("ollama", "pull", EMBEDDING_MODEL);
        assertThat(pull.getExitCode()).as(pull.getStderr()).isZero();

        var embeddingModel = EmbeddingModelUtils.create(new EmbeddingProperties(
                null, "http://" + ollama.getHost() + ":" + ollama.getMappedPort(11434), EMBEDDING_MODEL, null, null));
        var properties = new VectorStoreProperties(
                        null,
                        "http://" + chroma.getHost() + ":" + chroma.getMappedPort(8000),
                        null,
                        null,
                        null,
                        true,
                        null)
                .withCollection("it-" + UUID.randomUUID());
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
