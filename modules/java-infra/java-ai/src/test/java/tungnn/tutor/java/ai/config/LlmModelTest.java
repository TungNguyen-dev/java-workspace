package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class LlmModelTest {

    @Test
    void shouldListOnlySpecsThatParse() {
        for (var model : LlmModel.values()) {
            var parsed = LlmSpec.parse(model.spec());
            assertThat(parsed.provider()).as(model.name()).isEqualTo(model.provider());
        }
    }

    @Test
    void shouldFixTheEffortOfClaudeToMedium() {
        assertThat(LlmModel.CLAUDE_SONNET.spec()).isEqualTo("claude-chat:sonnet-5.5@medium");
        assertThat(LlmSpec.parse(LlmModel.CLAUDE_SONNET.spec()).effort()).isEqualTo("medium");
        assertThat(LlmModel.DEEPSEEK_FLASH.spec()).isEqualTo("deepseek:deepseek-flash");
        assertThat(LlmSpec.parse(LlmModel.ANTHROPIC_OPUS.spec()).effort()).isNull();
    }

    @Test
    void shouldKeepTheColonOfLocalModels() {
        assertThat(LlmModel.OLLAMA_QWEN3_8B.spec()).isEqualTo("ollama:qwen3:8b");
        assertThat(LlmSpec.parse(LlmModel.OLLAMA_QWEN3_8B.spec()).model()).isEqualTo("qwen3:8b");
    }

    @Test
    void shouldBuildEngineSpecsForTheClaudeModelsOnly() {
        assertThat(LlmModel.engineSpecs("claude-skill"))
                .containsExactly(
                        "claude-skill:opus-5.5@medium",
                        "claude-skill:sonnet-5.5@medium",
                        "claude-skill:haiku-5.5@medium",
                        "claude-skill:fable-5.2@medium");
    }

    @Test
    void shouldHaveUniqueSpecsWithoutTheEnumSeparator() {
        var specs = LlmModel.specs();
        assertThat(specs).doesNotHaveDuplicates().allMatch(s -> s.indexOf('|') < 0);
        assertThat(specs).hasSize(LlmModel.values().length);
        assertThat(LlmModel.typeOf(specs))
                .startsWith("enum:")
                .contains(Arrays.asList(LlmModel.values()).getFirst().spec());
    }
}
