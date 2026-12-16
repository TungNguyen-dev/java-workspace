package tungnn.tutor.java.tool.tcmbooktrans.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;

class TranslateEngineTest {

    @Test
    void shouldReadTheEngineFromTheHeadOfTheSpec() {
        assertThat(TranslateEngine.ofSpec("claude-skill")).isEqualTo(TranslateEngine.CLAUDE_SKILL);
        assertThat(TranslateEngine.ofSpec("Claude-Session:opus:high")).isEqualTo(TranslateEngine.CLAUDE_SESSION);
        assertThat(TranslateEngine.ofSpec("claude:opus")).isEqualTo(TranslateEngine.LLM);
        assertThat(TranslateEngine.ofSpec("deepseek")).isEqualTo(TranslateEngine.LLM);
        assertThat(TranslateEngine.ofSpec(null)).isEqualTo(TranslateEngine.LLM);
        assertThat(TranslateEngine.isEngineSpec("claude-session")).isTrue();
        assertThat(TranslateEngine.isEngineSpec("claude")).isFalse();
    }

    @Test
    void shouldTakeTheModelAndEffortOfAnEngineSpecAsAClaudeSpec() {
        assertThat(TranslateEngine.claudeSpec("claude-session:opus-5.5:high"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CLI, "claude-opus-5-5", "high"));
        assertThat(TranslateEngine.claudeSpec("claude-skill:sonnet"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CLI, "sonnet", null));
        assertThatThrownBy(() -> TranslateEngine.claudeSpec("claude-skill")).hasMessageContaining("needs a model");
        assertThat(TranslateEngine.claudeSpec("deepseek:deepseek-flash"))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
    }
}
