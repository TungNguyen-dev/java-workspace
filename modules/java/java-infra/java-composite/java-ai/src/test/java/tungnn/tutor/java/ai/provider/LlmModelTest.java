package tungnn.tutor.java.ai.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anthropic.models.messages.Model;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.ollama.api.OllamaModel;

class LlmModelTest {

    @Test
    void shouldResolveEveryKey() {
        for (var model : LlmModel.values()) {
            assertThat(LlmModel.of(model.key())).isSameAs(model);
        }
    }

    @Test
    void shouldWriteTheVersionInEveryClaudeKey() {
        assertThat(LlmModel.CLAUDE_SONNET_5_5.key()).isEqualTo("claude-sonnet-5.5");
        assertThat(LlmModel.CLAUDE_OPUS_5_5.key()).isEqualTo("claude-opus-5.5");
        assertThat(LlmModel.CLAUDE_FABLE_5_2.key()).isEqualTo("claude-fable-5.2");
    }

    @Test
    void shouldTakeEveryModelIdFromTheOfficialLibraries() {
        assertThat(LlmModel.CLAUDE_OPUS_5_5.id()).isEqualTo(Model.CLAUDE_OPUS_5_5.asString());
        assertThat(LlmModel.CLAUDE_SONNET_5_5.id()).isEqualTo(Model.CLAUDE_SONNET_5_5.asString());
        assertThat(LlmModel.CLAUDE_HAIKU_5_5.id()).isEqualTo(Model.CLAUDE_HAIKU_5_5.asString());
        assertThat(LlmModel.CLAUDE_FABLE_5_2.id()).isEqualTo(Model.CLAUDE_FABLE_5_2.asString());
        assertThat(LlmModel.DEEPSEEK_V4_FLASH.id()).isEqualTo(DeepSeekApi.ChatModel.DEEPSEEK_V4_FLASH.getValue());
        assertThat(LlmModel.GEMINI_3_6_FLASH.id())
                .isEqualTo(GoogleGenAiChatModel.ChatModel.GEMINI_3_6_FLASH.getValue());
        assertThat(LlmModel.QWEN3_4B.id()).isEqualTo(OllamaModel.QWEN3_4B.id());
        assertThat(LlmModel.QWEN2_5_3B.id()).isEqualTo(OllamaModel.QWEN_2_5_3B.id());
        for (var model : LlmModel.claude()) {
            assertThat(Model.of(model.id()).known()).as(model.name()).isNotNull();
        }
    }

    @Test
    void shouldKeepTheColonOfLocalModelIds() {
        assertThat(LlmModel.QWEN3_4B.key()).isEqualTo("qwen3-4b");
        assertThat(LlmModel.QWEN3_4B.id()).isEqualTo("qwen3:4b");
    }

    @Test
    void shouldDeclareTheEffortsOfEachModel() {
        assertThat(LlmModel.CLAUDE_SONNET_5_5.efforts()).containsExactlyInAnyOrder(LlmEffort.values());
        assertThat(LlmModel.GEMINI_3_6_FLASH.efforts())
                .containsExactlyInAnyOrder(LlmEffort.LOW, LlmEffort.MEDIUM, LlmEffort.HIGH);
        assertThat(LlmModel.DEEPSEEK_V4_FLASH.efforts()).containsExactlyInAnyOrder(LlmEffort.HIGH, LlmEffort.MAX);
        assertThat(LlmModel.QWEN3_4B.efforts()).isEmpty();
        assertThat(LlmModel.QWEN3_4B.supports(LlmEffort.LOW)).isFalse();
    }

    @Test
    void shouldHaveUniqueKeysWithoutTheCacheKeySeparators() {
        var keys = LlmModel.keys();
        assertThat(keys).doesNotHaveDuplicates().allMatch(k -> k.indexOf('|') < 0 && k.indexOf(':') < 0);
        assertThat(keys).hasSize(LlmModel.values().length);
        assertThat(Arrays.stream(LlmModel.values()).map(LlmModel::id)).doesNotHaveDuplicates();
    }

    @Test
    void shouldListTheKeysOfAnUnknownModel() {
        assertThatThrownBy(() -> LlmModel.of("gpt-4o"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("gpt-4o")
                .hasMessageContaining("deepseek-v4-flash");
    }

    @Test
    void shouldListTheEffortsOfEveryModel() {
        var efforts = LlmModel.effortKeysByModel();

        org.assertj.core.api.Assertions.assertThat(efforts.keySet()).containsExactlyElementsOf(LlmModel.keys());
        org.assertj.core.api.Assertions.assertThat(efforts.get("qwen3-4b")).isEmpty();
        org.assertj.core.api.Assertions.assertThat(efforts.get("gemini-3.6-flash"))
                .containsExactly("low", "medium", "high");
        org.assertj.core.api.Assertions.assertThat(efforts.get("claude-opus-5.5"))
                .containsExactly("low", "medium", "high", "xhigh", "max");
    }
}
