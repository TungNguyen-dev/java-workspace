package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ClaudeEngineSpecTest {

    @Test
    void shouldParseAnEngineSpecWithoutASkill() {
        var parsed = ClaudeEngineSpec.parse("claude-skill:opus-5.5@high", "claude-skill");

        assertThat(parsed.skill()).isNull();
        assertThat(parsed.spec()).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "opus-5.5", "high"));
    }

    @Test
    void shouldParseTheSkillOfAClaudeSkillSpec() {
        var parsed = ClaudeEngineSpec.parse("Claude-Skill/dich-sach-dong-y:opus-5.5@medium", "claude-skill");

        assertThat(parsed.skill()).isEqualTo("dich-sach-dong-y");
        assertThat(parsed.spec().model()).isEqualTo("claude-opus-5-5");
        assertThat(parsed.spec().effort()).isEqualTo("medium");
    }

    @Test
    void shouldFindTheEngineBehindTheSkill() {
        assertThat(ClaudeEngineSpec.engineOf("claude-skill/x:opus")).isEqualTo("claude-skill");
        assertThat(ClaudeEngineSpec.engineOf("claude-session:opus")).isEqualTo("claude-session");
        assertThat(ClaudeEngineSpec.engineOf("openrouter:anthropic/claude")).isEqualTo("openrouter");
        assertThat(ClaudeEngineSpec.engineOf(null)).isEmpty();
    }

    @Test
    void shouldRejectABadSkill() {
        assertThatThrownBy(() -> ClaudeEngineSpec.parse("claude-skill/:opus", "claude-skill"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClaudeEngineSpec.parse("claude-skill/a b:opus", "claude-skill"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClaudeEngineSpec.parse("claude-session/x:opus", "claude-session"))
                .hasMessageContaining("does not take a skill");
    }

    @Test
    void shouldRequireAModel() {
        assertThatThrownBy(() -> ClaudeEngineSpec.parse("claude-skill/x", "claude-skill"))
                .hasMessageContaining("needs a model");
    }
}
