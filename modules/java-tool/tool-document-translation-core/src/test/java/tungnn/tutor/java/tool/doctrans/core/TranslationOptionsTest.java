package tungnn.tutor.java.tool.doctrans.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TranslationOptionsTest {

    @Test
    void shouldRejectProfileNamesThatCannotBeAFileName() {
        assertThatThrownBy(() -> new TranslationOptions("../legal", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TranslationOptions("Legal VI", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldAllowNoProfileAndNoInstructions() {
        assertThat(TranslationOptions.of(null)).isEqualTo(TranslationOptions.NONE);
        assertThat(new TranslationOptions("legal", List.of()).text()).isEmpty();
    }

    @Test
    void shouldKeepTheOrderAndDropBlankInstructions() {
        var options = TranslationOptions.of(Arrays.asList(" first ", "  ", null, "second"));

        assertThat(options.instructions()).containsExactly("first", "second");
        assertThat(options.text()).isEqualTo("first\n\nsecond");
    }

    @Test
    void shouldLoadFilesThenInlineText(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("a.md"), "file rule");

        var options = TranslationOptions.load("legal", dir, " inline rule ");

        assertThat(options.instructions()).containsExactly("file rule", "inline rule");
    }
}
