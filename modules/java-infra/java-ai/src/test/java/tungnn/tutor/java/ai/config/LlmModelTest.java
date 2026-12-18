package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.claude.config.ClaudeModels;

class LlmModelTest {

    @Test
    void shouldListOnlySpecsThatParse() {
        for (var model : LlmModel.values()) {
            var head = model.spec().substring(0, model.spec().indexOf(':'));
            var parsed = model.engine() ? ClaudeEngineSpec.parse(model.spec(), head).spec() : LlmSpec.parse(model.spec());
            assertThat(parsed.provider()).as(model.name()).isEqualTo(model.provider());
        }
    }

    @Test
    void shouldFixTheEffortOfClaudeToMedium() {
        assertThat(LlmModel.CLAUDE_CHAT_SONNET.spec()).isEqualTo("claude-chat:sonnet-5.5@medium");
        assertThat(LlmSpec.parse(LlmModel.CLAUDE_CHAT_SONNET.spec()).effort()).isEqualTo("medium");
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
    void shouldSpellOutTheClaudeChatSkillAndSessionModels() {
        assertThat(LlmModel.CLAUDE_CHAT_OPUS.spec()).isEqualTo("claude-chat:opus-5.5@medium");
        assertThat(LlmModel.CLAUDE_SKILL_OPUS.spec()).isEqualTo("claude-skill:opus-5.5@medium");
        assertThat(LlmModel.CLAUDE_SESSION_HAIKU.spec()).isEqualTo("claude-session:haiku-5.5@medium");
        assertThat(LlmModel.CLAUDE_SKILL_OPUS.engine()).isTrue();
        assertThat(LlmModel.CLAUDE_CHAT_OPUS.engine()).isFalse();
        assertThat(LlmModel.engineSpecs("claude-session")).hasSize(4).allMatch(s -> s.startsWith("claude-session:"));
        assertThat(LlmModel.engineSpecs("foo")).isEmpty();
        assertThat(LlmModel.specs()).noneMatch(s -> s.startsWith("claude-skill") || s.startsWith("claude-session"));
    }

    @Test
    void shouldTakeTheAnthropicIdsFromClaudeModels() {
        assertThat(LlmModel.ANTHROPIC_OPUS.model()).isEqualTo(ClaudeModels.OPUS);
        assertThat(LlmModel.ANTHROPIC_SONNET.model()).isEqualTo(ClaudeModels.SONNET);
        assertThat(LlmModel.ANTHROPIC_HAIKU.model()).isEqualTo(ClaudeModels.HAIKU);
        assertThat(LlmModel.ANTHROPIC_FABLE.model()).isEqualTo(ClaudeModels.FABLE);
    }

    @Test
    void shouldHaveUniqueSpecsWithoutTheEnumSeparator() {
        var specs = LlmModel.specs();
        assertThat(specs).doesNotHaveDuplicates().allMatch(s -> s.indexOf('|') < 0);
        assertThat(specs).hasSize((int) Arrays.stream(LlmModel.values()).filter(m -> !m.engine()).count());
        assertThat(LlmModel.typeOf(specs))
                .startsWith("enum:")
                .contains(Arrays.asList(LlmModel.values()).getFirst().spec());
    }
}
