package tungnn.tutor.java.tool.doctrans.core.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;

class CsvFileTranslationCacheCompatibilityTest {

    @TempDir
    Path dir;

    @Test
    void shouldReadAnExistingMemoryFileKeyedOnTheRawSourceText() throws IOException {
        Files.writeString(
                dir.resolve("text-translation-memory_VI.csv"), "source,translation\r\n 石膏 ,thạch cao\r\n");

        var cache = new CsvFileTranslationCache(dir);

        assertThat(cache.find(LanguageCode.VI, " 石膏 ")).contains("thạch cao");
        assertThat(cache.find(LanguageCode.VI, "石膏")).isEmpty();
    }
}
