package tungnn.tutor.java.infra.document.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TikaUtilsTest {

    private static final String ENGLISH = "This is a perfectly normal English sentence about the weather today.";
    private static final String VIETNAMESE = "Đây là một câu tiếng Việt bình thường nói về thời tiết hôm nay.";

    @TempDir
    Path tempDir;

    @Test
    void shouldNotTruncateLongDocuments() throws Exception {
        var file = tempDir.resolve("long.txt");
        Files.writeString(file, "word ".repeat(40_000));

        assertThat(TikaUtils.extractContent(file).length()).isGreaterThan(150_000);
    }

    @Test
    void shouldNotTruncateLongStreams() throws Exception {
        var file = tempDir.resolve("long.txt");
        Files.writeString(file, "word ".repeat(40_000));

        try (var in = Files.newInputStream(file)) {
            assertThat(TikaUtils.extractContent(in).length()).isGreaterThan(150_000);
        }
    }

    @Test
    void shouldDetectLanguageOfClearText() {
        assertThat(TikaUtils.detectLanguage(ENGLISH)).isEqualTo("en");
        assertThat(TikaUtils.detectLanguage(VIETNAMESE)).isEqualTo("vi");
    }

    @Test
    void shouldReturnUnknownForBlankOrAmbiguousText() {
        assertThat(TikaUtils.detectLanguage(null)).isEqualTo(TikaUtils.UNKNOWN_LANGUAGE);
        assertThat(TikaUtils.detectLanguage("  ")).isEqualTo(TikaUtils.UNKNOWN_LANGUAGE);
        assertThat(TikaUtils.detectLanguage("ok")).isEqualTo(TikaUtils.UNKNOWN_LANGUAGE);
        assertThat(TikaUtils.detectLanguage("x y")).isEqualTo(TikaUtils.UNKNOWN_LANGUAGE);
    }

    @Test
    void shouldDetectLanguageConsistentlyAcrossThreads() throws Exception {
        try (var executor = Executors.newFixedThreadPool(8)) {
            var tasks = IntStream.range(0, 200)
                    .<Callable<String>>mapToObj(i -> () -> TikaUtils.detectLanguage(i % 2 == 0 ? ENGLISH : VIETNAMESE))
                    .toList();

            var results = executor.invokeAll(tasks);

            for (var i = 0; i < results.size(); i++) {
                assertThat(results.get(i).get()).isEqualTo(i % 2 == 0 ? "en" : "vi");
            }
        }
    }

    @Test
    void shouldDetectMediaTypeAndExtension() throws Exception {
        var file = tempDir.resolve("note.txt");
        Files.writeString(file, "hello");

        var mediaType = TikaUtils.detectMediaType(file);

        assertThat(mediaType.toString()).isEqualTo("text/plain");
        assertThat(TikaUtils.findExtensionByMediaType(mediaType)).contains("txt");
    }
}
