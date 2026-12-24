package tungnn.tutor.java.foundation.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ResourceUtilsTest {

    @Test
    void readsResourceAsUtf8() {
        assertThat(ResourceUtils.getResourceAsString("fixtures/sample.txt")).isEqualTo("Huế xin chào\n");
        assertThat(ResourceUtils.findResourceAsString("fixtures/sample.txt")).contains("Huế xin chào\n");
    }

    @Test
    void readsResourceFromANestedDirectory() throws IOException {
        var path = "fixtures/nested/sample.txt";

        assertThat(ResourceUtils.getResource(path).getPath()).endsWith(path);
        assertThat(ResourceUtils.findResource(path)).isPresent();
        try (var stream = ResourceUtils.getResourceAsStream(path)) {
            assertThat(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                    .isEqualTo("nested\n");
        }
        try (var stream = ResourceUtils.findResourceAsStream(path).orElseThrow()) {
            assertThat(stream.readAllBytes()).isNotEmpty();
        }
    }

    @Test
    void findReturnsEmptyForAMissingResource() {
        var path = "fixtures/missing.txt";

        assertThat(ResourceUtils.findResource(path)).isEmpty();
        assertThat(ResourceUtils.findResourceAsStream(path)).isEmpty();
        assertThat(ResourceUtils.findResourceAsString(path)).isEmpty();
    }

    @Test
    void getRejectsAMissingResource() {
        var path = "fixtures/missing.txt";

        assertThatThrownBy(() -> ResourceUtils.getResource(path))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(path);
        assertThatThrownBy(() -> ResourceUtils.getResourceAsStream(path))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(path);
        assertThatThrownBy(() -> ResourceUtils.getResourceAsString(path))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(path);
    }

    @Test
    void rejectsNullPath() {
        assertThatThrownBy(() -> ResourceUtils.findResource(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("resourcePath must not be null");
        assertThatThrownBy(() -> ResourceUtils.getResourceAsString(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsABlankPath() {
        assertThatThrownBy(() -> ResourceUtils.findResource("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ResourceUtils.getResourceAsString(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
