package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LlmChoiceTest {

    @Test
    void shouldParseABareKey() {
        var choice = LlmChoice.parse("deepseek-v4-flash");

        assertThat(choice.model()).isEqualTo(LlmModel.DEEPSEEK_V4_FLASH);
        assertThat(choice.skill()).isNull();
        assertThat(choice.engine()).isNull();
        assertThat(choice.spec()).isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-v4-flash"));
    }

    @Test
    void shouldParseTheEffortOfAClaudeKey() {
        var spec = LlmChoice.parse("claude-chat-sonnet-5.5@high").spec();

        assertThat(spec.provider()).isEqualTo(LlmProvider.CLAUDE_CHAT);
        assertThat(spec.model()).isEqualTo("claude-sonnet-5-5");
        assertThat(spec.effort()).isEqualTo("high");
        assertThat(LlmChoice.parse("claude-chat-sonnet-5.5").spec().effort()).isNull();
    }

    @Test
    void shouldParseTheSkillAndEffortOfAClaudeSkillKey() {
        var choice = LlmChoice.parse("claude-skill-opus-5.5/dich-sach-dong-y@high");

        assertThat(choice.engine()).isEqualTo("claude-skill");
        assertThat(choice.skill()).isEqualTo("dich-sach-dong-y");
        assertThat(choice.spec().effort()).isEqualTo("high");
        assertThat(LlmChoice.parse("claude-skill-opus-5.5").skill()).isNull();
    }

    @Test
    void shouldReadTheEngineOfASessionKey() {
        assertThat(LlmChoice.parse("claude-session-haiku-5.5").engine()).isEqualTo("claude-session");
    }

    @Test
    void shouldRejectASkillOnOtherKeys() {
        for (var text : new String[] {"claude-session-opus-5.5/x", "claude-chat-opus-5.5/x", "deepseek-v4-flash/x"}) {
            assertThatThrownBy(() -> LlmChoice.parse(text))
                    .as(text)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("does not take a skill");
        }
    }

    @Test
    void shouldRejectAnEffortOnNonClaudeKeys() {
        assertThatThrownBy(() -> LlmChoice.parse("deepseek-v4-flash@high"))
                .hasMessageContaining("does not take an effort");
        assertThatThrownBy(() -> LlmChoice.parse("anthropic-opus-5.5@high"))
                .hasMessageContaining("does not take an effort");
    }

    @Test
    void shouldRejectAnUnknownEffort() {
        assertThatThrownBy(() -> LlmChoice.parse("claude-chat-opus-5.5@fast")).hasMessageContaining("effort");
    }

    @Test
    void shouldRejectProviderModelSpecsAndUnknownKeys() {
        assertThatThrownBy(() -> LlmChoice.parse("deepseek:deepseek-v4-flash"))
                .hasMessageContaining("provider:model")
                .hasMessageContaining(LlmChoice.SYNTAX);
        assertThatThrownBy(() -> LlmChoice.parse("gpt-4o")).hasMessageContaining("Unknown LLM model");
        assertThatThrownBy(() -> LlmChoice.parse(" ")).hasMessageContaining("must not be blank");
        assertThatThrownBy(() -> LlmChoice.parse(null)).hasMessageContaining("must not be blank");
    }

    @Test
    void shouldIgnoreCaseAndSurroundingSpaces() {
        assertThat(LlmChoice.parse("  DeepSeek-V4-Flash ").model()).isEqualTo(LlmModel.DEEPSEEK_V4_FLASH);
    }
}
