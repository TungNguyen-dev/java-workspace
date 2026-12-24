package tungnn.tutor.java.foundation.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ResourceUtilsTest {

    @Test
    void readsResourceAsUtf8() {
        assertThat(ResourceUtils.getResourceAsString("fixtures/sample.txt")).isEqualTo("Huế xin chào\n");
        assertThat(ResourceUtils.findResourceAsString("fixtures/sample.txt")).isPresent();
    }

    @Test
    void missingResourceIsReportedClearly() {
        assertThat(ResourceUtils.findResourceAsString("fixtures/missing.txt")).isEmpty();
        assertThat(ResourceUtils.getResource("fixtures/missing.txt")).isNull();
        assertThat(ResourceUtils.getResourceAsStream("fixtures/missing.txt")).isNull();
        assertThatThrownBy(() -> ResourceUtils.getResourceAsString("fixtures/missing.txt"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fixtures/missing.txt");
    }

    @Test
    void rejectsNullName() {
        assertThatThrownBy(() -> ResourceUtils.getResourceAsString(null)).isInstanceOf(NullPointerException.class);
    }
}
