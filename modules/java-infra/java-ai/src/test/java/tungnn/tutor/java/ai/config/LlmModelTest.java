package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import com.anthropic.models.messages.Model;

class LlmModelTest {

    @Test
    void shouldResolveEveryKeyToASpecOfItsProvider() {
        for (var model : LlmModel.values()) {
            assertThat(LlmModel.of(model.key())).isSameAs(model);
            assertThat(model.spec(null).provider()).as(model.name()).isEqualTo(model.provider());
        }
    }

    @Test
    void shouldWriteTheVersionInEveryClaudeKey() {
        assertThat(LlmModel.CLAUDE_CHAT_SONNET_5_5.key()).isEqualTo("claude-chat-sonnet-5.5");
        assertThat(LlmModel.CLAUDE_SKILL_OPUS_5_5.key()).isEqualTo("claude-skill-opus-5.5");
        assertThat(LlmModel.CLAUDE_SESSION_HAIKU_5_5.key()).isEqualTo("claude-session-haiku-5.5");
        assertThat(LlmModel.CLAUDE_CHAT_FABLE_5_2.key()).isEqualTo("claude-chat-fable-5.2");
    }

    @Test
    void shouldTakeTheEffortOnlyForClaudeCliModels() {
        assertThat(LlmModel.CLAUDE_CHAT_SONNET_5_5.spec("high").effort()).isEqualTo("high");
        assertThat(LlmModel.CLAUDE_SKILL_OPUS_5_5.spec(null).effort()).isNull();
        assertThat(LlmModel.DEEPSEEK_FLASH.spec("high").effort()).isNull();
        assertThat(LlmModel.ANTHROPIC_OPUS_5_5.spec(null).effort()).isNull();
    }

    @Test
    void shouldKeepTheColonOfLocalModels() {
        assertThat(LlmModel.OLLAMA_QWEN3_8B.key()).isEqualTo("ollama-qwen3-8b");
        assertThat(LlmModel.OLLAMA_QWEN3_8B.spec(null).model()).isEqualTo("qwen3:8b");
    }

    @Test
    void shouldListEngineKeysForTheClaudeModelsOnly() {
        assertThat(LlmModel.engineKeys("claude-skill"))
                .containsExactly(
                        "claude-skill-opus-5.5",
                        "claude-skill-sonnet-5.5",
                        "claude-skill-haiku-5.5",
                        "claude-skill-fable-5.2");
        assertThat(LlmModel.engineKeys("claude-session")).hasSize(4).allMatch(k -> k.startsWith("claude-session-"));
        assertThat(LlmModel.engineKeys("foo")).isEmpty();
        assertThat(LlmModel.keys()).noneMatch(k -> k.startsWith("claude-skill") || k.startsWith("claude-session"));
        assertThat(LlmModel.CLAUDE_SKILL_OPUS_5_5.engine()).isTrue();
        assertThat(LlmModel.CLAUDE_CHAT_OPUS_5_5.engine()).isFalse();
    }

    @Test
    void shouldTakeTheAnthropicIdsFromTheSdk() {
        assertThat(LlmModel.ANTHROPIC_OPUS_5_5.model()).isEqualTo(Model.CLAUDE_OPUS_5_5.asString());
        assertThat(LlmModel.ANTHROPIC_SONNET_5_5.model()).isEqualTo(Model.CLAUDE_SONNET_5_5.asString());
        assertThat(LlmModel.ANTHROPIC_HAIKU_5_5.model()).isEqualTo(Model.CLAUDE_HAIKU_5_5.asString());
        assertThat(LlmModel.ANTHROPIC_FABLE_5_2.model()).isEqualTo(Model.CLAUDE_FABLE_5_2.asString());
        for (var model : LlmModel.values()) {
            if (model.provider() == LlmProvider.ANTHROPIC) {
                assertThat(Model.of(model.model()).known()).as(model.name()).isNotNull();
            }
        }
    }

    @Test
    void shouldHaveUniqueKeysWithoutTheEnumSeparator() {
        var keys = LlmModel.keys();
        assertThat(keys).doesNotHaveDuplicates().allMatch(k -> k.indexOf('|') < 0 && k.indexOf(':') < 0);
        assertThat(keys).hasSize((int) Arrays.stream(LlmModel.values()).filter(m -> !m.engine()).count());
        assertThat(Arrays.stream(LlmModel.values()).map(LlmModel::key)).doesNotHaveDuplicates();
        assertThat(LlmModel.typeOf(keys)).startsWith("enum:").contains(LlmModel.values()[0].key());
    }

    @Test
    void shouldListTheKeysOfAnUnknownModel() {
        assertThatThrownBy(() -> LlmModel.of("gpt-4o"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gpt-4o")
                .hasMessageContaining("deepseek-flash");
    }
}
