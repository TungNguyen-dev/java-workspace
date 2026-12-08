package tungnn.tutor.java.tool.tcmbooktrans.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TranslateEngineTest {

    @Test
    void shouldDefaultToLlmWhenTheEnvIsMissingOrBlank() {
        assertThat(TranslateEngine.fromEnv(Map.<String, String>of()::get)).isEqualTo(TranslateEngine.LLM);
        assertThat(TranslateEngine.fromEnv(Map.of(TranslateEngine.ENV, " ")::get))
                .isEqualTo(TranslateEngine.LLM);
    }

    @Test
    void shouldReadTheEngineFromTheEnv() {
        assertThat(TranslateEngine.fromEnv(Map.of(TranslateEngine.ENV, "claude-skill")::get))
                .isEqualTo(TranslateEngine.CLAUDE_SKILL);
        assertThat(TranslateEngine.fromEnv(Map.of(TranslateEngine.ENV, "CLAUDE_SKILL")::get))
                .isEqualTo(TranslateEngine.CLAUDE_SKILL);
    }

    @Test
    void shouldNameTheVariableWhenTheValueIsUnknown() {
        assertThatThrownBy(() -> TranslateEngine.fromEnv(Map.of(TranslateEngine.ENV, "x")::get))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(TranslateEngine.ENV)
                .hasMessageContaining("Unknown translate engine");
    }

    @Test
    void shouldReadTheClaudeSessionEngine() {
        assertThat(TranslateEngine.parse("claude-session")).isEqualTo(TranslateEngine.CLAUDE_SESSION);
        assertThat(TranslateEngine.parse("CLAUDE_SESSION")).isEqualTo(TranslateEngine.CLAUDE_SESSION);
    }
}
