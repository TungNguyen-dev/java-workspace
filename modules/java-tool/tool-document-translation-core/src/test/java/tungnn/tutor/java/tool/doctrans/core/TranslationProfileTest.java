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

class TranslationProfileTest {

    @Test
    void shouldRejectNamesThatCannotBeAFileName() {
        assertThatThrownBy(() -> new TranslationProfile("../legal", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TranslationProfile("Legal VI", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldAllowNoInstructions() {
        assertThat(new TranslationProfile("legal", null).instructions()).isEmpty();
        assertThat(new TranslationProfile("legal", List.of()).text()).isEmpty();
    }

    @Test
    void shouldKeepTheOrderAndDropBlankInstructions() {
        var profile = new TranslationProfile("legal", Arrays.asList(" first ", "  ", null, "second"));

        assertThat(profile.instructions()).containsExactly("first", "second");
        assertThat(profile.text()).isEqualTo("first\n\nsecond");
    }

    @Test
    void shouldLoadFilesThenInlineText(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("a.md"), "file rule");

        var profile = TranslationProfile.load("legal", dir, " inline rule ");

        assertThat(profile.instructions()).containsExactly("file rule", "inline rule");
    }
}
