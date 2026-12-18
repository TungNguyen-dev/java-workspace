package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;

class TranslationEngineTest {

    @Test
    void shouldReadTheEngineFromTheHeadOfTheSpec() {
        assertThat(TranslationEngine.ofSpec("claude-skill")).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(TranslationEngine.ofSpec("Claude-Session:opus@high")).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(TranslationEngine.ofSpec("claude-chat:opus")).isEqualTo(TranslationEngine.LLM);
        assertThat(TranslationEngine.ofSpec("deepseek")).isEqualTo(TranslationEngine.LLM);
        assertThat(TranslationEngine.ofSpec(null)).isEqualTo(TranslationEngine.LLM);
        assertThat(TranslationEngine.isEngineSpec("claude-session")).isTrue();
        assertThat(TranslationEngine.isEngineSpec("claude")).isFalse();
    }

    @Test
    void shouldReadTheSkillOfAClaudeSkillSpec() {
        assertThat(TranslationEngine.skillOf("claude-skill/dich-sach-dong-y:opus@high"))
                .isEqualTo("dich-sach-dong-y");
        assertThat(TranslationEngine.ofSpec("claude-skill/dich-sach-dong-y:opus"))
                .isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(TranslationEngine.skillOf("claude-skill:opus")).isNull();
        assertThat(TranslationEngine.skillOf("claude-session:opus")).isNull();
        assertThat(TranslationEngine.skillOf("deepseek:deepseek-flash")).isNull();
        assertThat(TranslationEngine.claudeSpec("claude-skill/x:sonnet@low"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "sonnet", "low"));
    }

    @Test
    void shouldTakeTheModelAndEffortOfAnEngineSpecAsAClaudeSpec() {
        assertThat(TranslationEngine.claudeSpec("claude-session:opus-5.5@high"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-opus-5-5", "high"));
        assertThat(TranslationEngine.claudeSpec("claude-skill:sonnet"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "sonnet", null));
        assertThatThrownBy(() -> TranslationEngine.claudeSpec("claude-skill")).hasMessageContaining("needs a model");
        assertThat(TranslationEngine.claudeSpec("deepseek:deepseek-flash"))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
    }
}
