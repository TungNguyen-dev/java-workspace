package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;

class TranslationEngineTest {

    @Test
    void shouldReadTheEngineFromTheKey() {
        assertThat(TranslationEngine.ofSpec("claude-skill-opus-5.5")).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(TranslationEngine.ofSpec("Claude-Session-Opus-5.5@high")).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(TranslationEngine.ofSpec("claude-chat-opus-5.5")).isEqualTo(TranslationEngine.LLM);
        assertThat(TranslationEngine.ofSpec("deepseek-v4-flash")).isEqualTo(TranslationEngine.LLM);
        assertThat(TranslationEngine.isEngineSpec("claude-session-haiku-5.5")).isTrue();
        assertThat(TranslationEngine.isEngineSpec("anthropic-opus-5.5")).isFalse();
        assertThatThrownBy(() -> TranslationEngine.ofSpec(null)).hasMessageContaining("must not be blank");
    }

    @Test
    void shouldReadTheSkillOfAClaudeSkillKey() {
        assertThat(TranslationEngine.skillOf("claude-skill-opus-5.5/dich-sach-dong-y@high"))
                .isEqualTo("dich-sach-dong-y");
        assertThat(TranslationEngine.skillOf("claude-skill-opus-5.5")).isNull();
        assertThat(TranslationEngine.skillOf("claude-session-opus-5.5")).isNull();
        assertThat(TranslationEngine.skillOf("deepseek-v4-flash")).isNull();
    }

    @Test
    void shouldTakeTheModelAndEffortOfAnEngineKeyAsAClaudeSpec() {
        assertThat(TranslationEngine.claudeSpec("claude-session-opus-5.5@high"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-opus-5-5", "high"));
        assertThat(TranslationEngine.claudeSpec("claude-skill-sonnet-5.5/x@low"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-sonnet-5-5", "low"));
        assertThat(TranslationEngine.claudeSpec("deepseek-v4-flash"))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-v4-flash"));
        assertThatThrownBy(() -> TranslationEngine.claudeSpec("claude-skill")).hasMessageContaining("Unknown LLM model");
    }

    @Test
    void shouldTurnAnEngineKeyIntoTheChatKeyOfTheSameModel() {
        assertThat(TranslationEngine.plainSpec("claude-session-opus-5.5@high")).isEqualTo("claude-chat-opus-5.5@high");
        assertThat(TranslationEngine.plainSpec("claude-skill-haiku-5.5/x")).isEqualTo("claude-chat-haiku-5.5");
        assertThat(TranslationEngine.plainSpec("deepseek-v4-flash")).isEqualTo("deepseek-v4-flash");
    }
}
