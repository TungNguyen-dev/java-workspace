package tungnn.tutor.java.ai.provider;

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

    @Test
    void shouldListTheModelsEachProviderRuns() {
        assertThat(LlmProvider.CLAUDE_CHAT.models()).containsExactly(LlmModel.claude());
        assertThat(LlmProvider.CLAUDE_SESSION.models()).containsExactly(LlmModel.claude());
        assertThat(LlmProvider.CLAUDE_SKILL.models()).containsExactly(LlmModel.claude());
        assertThat(LlmProvider.ANTHROPIC.models()).containsExactly(LlmModel.claude());
        assertThat(LlmProvider.DEEPSEEK.supports(LlmModel.DEEPSEEK_V4_FLASH)).isTrue();
        assertThat(LlmProvider.DEEPSEEK.supports(LlmModel.GEMINI_3_6_FLASH)).isFalse();
        assertThat(LlmProvider.OPENAI.models()).isEmpty();
    }

    @Test
    void shouldKeepTheEnginesOutOfTheChatKeys() {
        assertThat(LlmProvider.keys()).contains("claude-chat", "claude-session", "claude-skill", "anthropic");
        assertThat(LlmProvider.chatKeys()).contains("claude-chat").doesNotContain("claude-session", "claude-skill");
        assertThat(LlmProvider.keys()).doesNotContain("openai");
        assertThat(LlmProvider.CLAUDE_SKILL.asChat()).isEqualTo(LlmProvider.CLAUDE_CHAT);
        assertThat(LlmProvider.ANTHROPIC.asChat()).isEqualTo(LlmProvider.ANTHROPIC);
    }

    @Test
    void shouldTakeAnEffortOnlyWhereTheFactoryMapsIt() {
        assertThat(LlmProvider.CLAUDE_CHAT.takesEffort()).isTrue();
        assertThat(LlmProvider.ANTHROPIC.takesEffort()).isTrue();
        assertThat(LlmProvider.GOOGLE_GENAI.takesEffort()).isTrue();
        assertThat(LlmProvider.DEEPSEEK.takesEffort()).isTrue();
        assertThat(LlmProvider.OLLAMA.takesEffort()).isFalse();
        assertThat(LlmProvider.CLAUDE_CHAT.maxTemperature()).isNull();
        assertThat(LlmProvider.ANTHROPIC.maxTemperature()).isEqualTo(1.0);
    }

    @Test
    void shouldListModelsByProviderWithoutTheEnginesForChat() {
        var chat = LlmProvider.modelKeysByProvider(true);
        var all = LlmProvider.modelKeysByProvider(false);

        org.assertj.core.api.Assertions.assertThat(chat.keySet()).containsExactlyElementsOf(LlmProvider.chatKeys());
        org.assertj.core.api.Assertions.assertThat(all.keySet()).containsExactlyElementsOf(LlmProvider.keys());
        org.assertj.core.api.Assertions.assertThat(chat).doesNotContainKey("claude-session");
        org.assertj.core.api.Assertions.assertThat(all).containsKey("claude-session");
        org.assertj.core.api.Assertions.assertThat(chat.get("ollama")).containsExactly("qwen3-4b");
    }
}
