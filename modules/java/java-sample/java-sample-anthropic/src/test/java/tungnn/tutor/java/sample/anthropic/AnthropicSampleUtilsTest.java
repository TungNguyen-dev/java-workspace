package tungnn.tutor.java.sample.anthropic;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AnthropicSampleUtilsTest {

    @Test
    void rejectsMissingApiKey() {
        assertThatThrownBy(() -> AnthropicSampleUtils.requireApiKey(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY is not set");
        assertThatThrownBy(() -> AnthropicSampleUtils.requireApiKey(" ")).isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> AnthropicSampleUtils.requireApiKey("test-key")).doesNotThrowAnyException();
    }
}
