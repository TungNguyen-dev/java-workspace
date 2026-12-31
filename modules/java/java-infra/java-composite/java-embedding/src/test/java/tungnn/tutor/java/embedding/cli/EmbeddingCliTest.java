package tungnn.tutor.java.embedding.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import tungnn.tutor.java.embedding.FakeEmbeddingModel;
import tungnn.tutor.java.embedding.factory.VectorIndex;

class EmbeddingCliTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final VectorIndex index =
            new VectorIndex(SimpleVectorStore.builder(new FakeEmbeddingModel()).build(), source -> {});
    private int indexesCreated;

    private int run(String... args) {
        out.reset();
        return EmbeddingCli.run(args, new PrintStream(out, true, StandardCharsets.UTF_8), () -> {
            indexesCreated++;
            return index;
        });
    }

    private String output() {
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test
    void shouldIngestAndSearchWithTopK() throws Exception {
        Files.writeString(dir.resolve("cooking.txt"), "Boil the pasta in salted water and add tomato sauce.");
        Files.writeString(dir.resolve("java.txt"), "Gradle and Maven are build tools for the JVM and Java projects.");

        assertThat(run("ingest", dir.toString())).isZero();
        assertThat(output()).contains("Ingested 2 files");

        assertThat(run("search", "which build tools for java", "--top-k=1")).isZero();
        assertThat(output()).contains("java.txt").doesNotContain("cooking.txt");
    }

    @Test
    void shouldPrintUsageWithoutCreatingTheIndex() {
        assertThat(run("search")).isEqualTo(1);
        assertThat(run("nope", "x")).isEqualTo(1);
        assertThat(run("search", "--top-k", "1")).isEqualTo(1);
        assertThat(output()).startsWith("Usage:");
        assertThat(indexesCreated).isZero();
    }

    @Test
    void shouldRejectBadOptionsBeforeCreatingTheIndex() {
        assertThat(run("search", "query", "--nope", "1")).isEqualTo(2);
        assertThat(output()).contains("Error: Unknown option: --nope");
        assertThat(run("ingest", "docs", "--top-k", "1")).isEqualTo(2);
        assertThat(output()).contains("Error: Unknown option: --top-k");
        assertThat(run("search", "query", "--model", "m")).isEqualTo(2);
        assertThat(run("ask", "question", "--top-k")).isEqualTo(2);
        assertThat(output()).contains("Error: Missing value for --top-k");
        assertThat(run("search", "query", "--top-k", "many")).isEqualTo(2);
        assertThat(indexesCreated).isZero();
    }
}
