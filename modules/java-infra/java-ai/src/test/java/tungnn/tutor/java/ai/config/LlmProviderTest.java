package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LlmProviderTest {

    @Test
    void defaultConcurrencyShouldDependOnProvider() {
        assertThat(LlmProvider.OLLAMA.defaultConcurrency(5)).isEqualTo(1);
        assertThat(LlmProvider.CLAUDE_CHAT.defaultConcurrency(5)).isEqualTo(2);
        assertThat(LlmProvider.GOOGLE_GENAI.defaultConcurrency(5)).isEqualTo(10);
        assertThat(LlmProvider.DEEPSEEK.defaultConcurrency(5)).isEqualTo(10);
        assertThat(LlmProvider.OPENAI.defaultConcurrency(5)).isEqualTo(5);
    }
}
