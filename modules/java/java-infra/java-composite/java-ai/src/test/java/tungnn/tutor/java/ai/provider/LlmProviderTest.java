package tungnn.tutor.java.ai.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LlmProviderTest {

    @Test
    void defaultConcurrencyShouldDependOnProvider() {
        assertThat(LlmProvider.OLLAMA.defaultConcurrency(5)).isEqualTo(1);
        assertThat(LlmProvider.CLAUDE_CLI.defaultConcurrency(5)).isEqualTo(2);
        assertThat(LlmProvider.GOOGLE_GENAI.defaultConcurrency(5)).isEqualTo(10);
        assertThat(LlmProvider.DEEPSEEK.defaultConcurrency(5)).isEqualTo(10);
        assertThat(LlmProvider.OPENAI.defaultConcurrency(5)).isEqualTo(5);
    }

    @Test
    void shouldListTheModelsEachProviderRuns() {
        assertThat(LlmProvider.CLAUDE_CLI.models()).containsExactly(LlmModel.claude());
        assertThat(LlmProvider.ANTHROPIC.models()).containsExactly(LlmModel.claude());
        assertThat(LlmProvider.DEEPSEEK.supports(LlmModel.DEEPSEEK_V4_FLASH)).isTrue();
        assertThat(LlmProvider.DEEPSEEK.supports(LlmModel.GEMINI_3_6_FLASH)).isFalse();
        assertThat(LlmProvider.OPENAI.models()).isEmpty();
    }

    @Test
    void shouldListOneClaudeCliProvider() {
        assertThat(LlmProvider.keys()).contains("claude-cli", "anthropic").doesNotContain("openai");
    }

    @Test
    void shouldRejectTheOldClaudeCliNamesAndSayWhatToUse() {
        assertThatThrownBy(() -> LlmProvider.from("claude-chat"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("LLM provider 'claude-chat' is no longer supported, use claude-cli");
        assertThatThrownBy(() -> LlmProvider.from("claude-session")).hasMessageContaining("--claude-session");
        assertThatThrownBy(() -> LlmProvider.from("CLAUDE_SKILL")).hasMessageContaining("--skill");
    }

    @Test
    void shouldTakeAnEffortOnlyWhereTheFactoryMapsIt() {
        assertThat(LlmProvider.CLAUDE_CLI.takesEffort()).isTrue();
        assertThat(LlmProvider.ANTHROPIC.takesEffort()).isTrue();
        assertThat(LlmProvider.GOOGLE_GENAI.takesEffort()).isTrue();
        assertThat(LlmProvider.DEEPSEEK.takesEffort()).isTrue();
        assertThat(LlmProvider.OLLAMA.takesEffort()).isFalse();
        assertThat(LlmProvider.CLAUDE_CLI.maxTemperature()).isNull();
        assertThat(LlmProvider.ANTHROPIC.maxTemperature()).isEqualTo(1.0);
    }

    @Test
    void shouldListModelsByProvider() {
        var models = LlmProvider.modelKeysByProvider();

        assertThat(models.keySet()).containsExactlyElementsOf(LlmProvider.keys());
        assertThat(models.get("ollama")).containsExactly("qwen3-4b");
    }
}
