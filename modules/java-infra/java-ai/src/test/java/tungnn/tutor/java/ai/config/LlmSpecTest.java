package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LlmSpecTest {

    @Test
    void shouldParseProviderAndModel() {
        assertThat(LlmSpec.parse("claude-chat:opus")).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "opus"));
        assertThat(LlmSpec.parse("deepseek:deepseek-flash"))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
    }

    @Test
    void shouldRequireAModel() {
        for (var text : new String[] {"claude-chat", "deepseek", "deepseek:", "claude-chat:@high", "claude-chat:"}) {
            assertThatThrownBy(() -> LlmSpec.parse(text))
                    .as(text)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("needs a model");
        }
        assertThatThrownBy(() -> new LlmSpec(LlmProvider.OPENAI, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("needs a model");
    }

    @Test
    void shouldKeepTheColonsOfTheModel() {
        var spec = LlmSpec.parse("ollama:qwen3:8b");

        assertThat(spec.provider()).isEqualTo(LlmProvider.OLLAMA);
        assertThat(spec.model()).isEqualTo("qwen3:8b");
        assertThat(spec).hasToString("ollama:qwen3:8b");
        assertThat(spec.isClaudeCli()).isFalse();
    }

    @Test
    void shouldTellWhichBackendsAreClaude() {
        assertThat(LlmSpec.parse("claude-chat:sonnet").isClaude()).isTrue();
        assertThat(LlmSpec.parse("claude-chat:opus").isClaude()).isTrue();
        assertThat(LlmSpec.parse("anthropic:claude-sonnet-5-5").isClaude()).isTrue();
        assertThat(LlmSpec.parse("deepseek:deepseek-flash").isClaude()).isFalse();
        assertThat(LlmSpec.parse("ollama:qwen3:8b").isClaude()).isFalse();
    }

    @Test
    void shouldParseTheEffortOfClaude() {
        assertThat(LlmSpec.parse("claude-chat:opus@low"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "opus", "low"));
        assertThat(LlmSpec.parse("claude-chat:opus@HIGH"))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "opus", "high"));
        assertThat(LlmSpec.parse("claude-chat:sonnet@medium")).hasToString("claude-chat:sonnet@medium");
        assertThat(LlmSpec.parse("claude-chat:opus").effort()).isNull();
        assertThat(LlmSpec.parse("claude-chat:opus@max").provider()).isEqualTo(LlmProvider.CLAUDE_CHAT);
    }

    @Test
    void shouldExpandTheShortNameOfAClaudeModel() {
        assertThat(LlmSpec.parse("claude-chat:opus-5.5@high").model()).isEqualTo("claude-opus-5-5");
        assertThat(LlmSpec.parse("claude-chat:fable-5.2").model()).isEqualTo("claude-fable-5-2");
        assertThat(LlmSpec.parse("anthropic:sonnet-5.5").model()).isEqualTo("claude-sonnet-5-5");
        assertThat(LlmSpec.parse("claude-chat:opus").model()).isEqualTo("opus");
        assertThat(LlmSpec.parse("claude-chat:claude-opus-5-5").model()).isEqualTo("claude-opus-5-5");
        assertThat(LlmSpec.parse("ollama:opus-5.5").model()).isEqualTo("opus-5.5");
    }

    @Test
    void shouldKeepTheAtSignOfOtherBackends() {
        var spec = LlmSpec.parse("ollama:model@latest");

        assertThat(spec.model()).isEqualTo("model@latest");
        assertThat(spec.effort()).isNull();
    }

    @Test
    void shouldRejectTheColonFormOfTheEffort() {
        assertThatThrownBy(() -> LlmSpec.parse("claude-chat:opus:high"))
                .hasMessageContaining("claude-chat:model@effort");
        assertThatThrownBy(() -> LlmSpec.parse("claude-chat:opus-5.5:HIGH"))
                .hasMessageContaining("claude-chat:model@effort");
    }

    @Test
    void shouldRejectAnUnknownEffort() {
        assertThatThrownBy(() -> LlmSpec.parse("claude-chat:opus@bogus")).hasMessageContaining("Unknown effort");
        assertThatThrownBy(() -> LlmSpec.parse("claude-chat:opus:bogus")).hasMessageContaining("Unknown effort");
    }

    @Test
    void shouldRejectAnEffortForOtherBackends() {
        assertThatThrownBy(() -> LlmSpec.parse("deepseek:deepseek-flash:high"))
                .hasMessageContaining("Only claude-chat takes an effort");
        assertThatThrownBy(() -> LlmSpec.parse("deepseek:deepseek-flash@high"))
                .hasMessageContaining("Only claude-chat takes an effort");
        assertThat(LlmSpec.parse("ollama:qwen2.5:3b").model()).isEqualTo("qwen2.5:3b");
    }

    @Test
    void shouldRejectTheOldClaudeNames() {
        for (var text : new String[] {"claude:opus", "claude-cli:opus", "CLAUDE_CLI:opus@high"}) {
            assertThatThrownBy(() -> LlmSpec.parse(text))
                    .as(text)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("was renamed, use claude-chat");
        }
    }

    @Test
    void shouldRejectBlankAndUnknownBackends() {
        assertThatThrownBy(() -> LlmSpec.parse(" ")).hasMessageContaining("must not be blank");
        assertThatThrownBy(() -> LlmSpec.parse("nope:model")).hasMessageContaining("Unknown LLM provider");
    }

    @org.junit.jupiter.api.Test
    void shouldParseProviderNamesWrittenInUpperCase() {
        org.assertj.core.api.Assertions.assertThat(
                        LlmSpec.parse("DEEPSEEK:deepseek-flash").provider())
                .isEqualTo(LlmProvider.DEEPSEEK);
        org.assertj.core.api.Assertions.assertThat(
                        LlmSpec.parse("CLAUDE_CHAT:opus@high").effort())
                .isEqualTo("high");
    }

    @org.junit.jupiter.api.Test
    void shouldRejectAnUnknownEffortInCheckEffort() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> LlmSpec.checkEffort("effort", "turbo"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid value for effort");
        LlmSpec.checkEffort("effort", null);
        LlmSpec.checkEffort("effort", " HIGH ");
    }
}
