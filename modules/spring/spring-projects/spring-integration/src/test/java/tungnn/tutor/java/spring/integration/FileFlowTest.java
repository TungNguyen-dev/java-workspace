package tungnn.tutor.java.spring.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class FileFlowTest {

    @TempDir
    static Path root;

    @DynamicPropertySource
    static void directories(DynamicPropertyRegistry registry) {
        registry.add("demo.input-dir", () -> root.resolve("in").toString());
        registry.add("demo.output-dir", () -> root.resolve("out").toString());
    }

    @Test
    void upperCasesIncomingFiles() throws IOException, InterruptedException {
        Files.createDirectories(root.resolve("in"));
        Files.writeString(root.resolve("in/note.txt"), "hello");
        Path output = root.resolve("out/note.txt");

        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!Files.exists(output) && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }

        assertThat(output).hasContent("HELLO");
    }
}
