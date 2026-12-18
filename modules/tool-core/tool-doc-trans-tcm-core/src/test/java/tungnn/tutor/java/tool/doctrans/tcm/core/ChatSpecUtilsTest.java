package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;

class ChatSpecUtilsTest {

    @Test
    void shouldRequireAModelWhenNothingIsConfigured() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), key -> null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DEV_DESK_DEFAULT_MODEL")
                .hasMessageContaining("<provider>:<model>");
    }

    @Test
    void shouldIgnoreTheLegacyProviderVariable() {
        var env = Map.of("DOCTRANS_TRANSLATOR_PROVIDER", "anthropic:claude-sonnet-5-5");

        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), env::get))
                .hasMessageContaining("No LLM is configured");
    }

    @Test
    void shouldIgnoreTheNamesFromBeforeTheRename() {
        var env = Map.of(
                "DOCTRANS_TRANSLATOR_MODEL", "openai:gpt-4o-mini",
                "DOCTRANS_LLM_DEFAULT", "openai:gpt-4o-mini",
                "DOCTRANS_LLM_CLEAN_MARKDOWN", "openai:gpt-4o-mini");

        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), env::get))
                .hasMessageContaining("No LLM is configured");
    }

    @Test
    void shouldReadTheDefaultFromTheModelVariable() {
        var env = Map.of(
                "DEV_DESK_DEFAULT_MODEL", "openai:gpt-4o-mini",
                "DOCTRANS_TRANSLATOR_PROVIDER", "anthropic:claude-sonnet-5-5");

        var specs = ChatSpecUtils.resolve(Map.of(), env::get);

        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(new LlmSpec(LlmProvider.OPENAI, "gpt-4o-mini"));
    }

    @Test
    void shouldRejectADefaultWithoutAModel() {
        var env = Map.of("DEV_DESK_DEFAULT_MODEL", "openai");

        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), env::get)).hasMessageContaining("needs a model");
    }

    @Test
    void shouldNotNeedADefaultWhenEveryStepHasItsOwnLlm() {
        var env = Map.of(
                "TCM_LLM_CORRECT_TEXT", "deepseek:deepseek-flash",
                "TCM_LLM_TRANSLATE", "claude-chat:sonnet",
                "TCM_LLM_REFINE_TRANSLATION", "deepseek:deepseek-flash",
                "TCM_LLM_FORMAT_FORMULAS", "deepseek:deepseek-flash");

        assertThat(ChatSpecUtils.resolve(Map.of(), env::get)).hasSize(4);
    }

    @Test
    void shouldApplyOptionsBeforeStepVariablesBeforeTheDefault() {
        var env = Map.of(
                "TCM_LLM_DEFAULT", "ollama:qwen3:8b",
                "TCM_LLM_TRANSLATE", "claude-chat:sonnet",
                "TCM_LLM_FORMAT_FORMULAS", "openai:gpt-4o-mini");

        var specs = ChatSpecUtils.resolve(
                Map.of("translate", "claude-chat:opus", "correct-text", "deepseek:deepseek-flash"), env::get);

        assertThat(specs.get(StepId.TRANSLATE)).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "opus"));
        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
        assertThat(specs.get(StepId.FORMAT_FORMULAS)).isEqualTo(new LlmSpec(LlmProvider.OPENAI, "gpt-4o-mini"));
        assertThat(specs.get(StepId.REFINE_TRANSLATION)).isEqualTo(new LlmSpec(LlmProvider.OLLAMA, "qwen3:8b"));
    }

    @Test
    void shouldRejectStepsWithoutAnLlm() {
        assertThatThrownBy(() ->
                        ChatSpecUtils.resolve(Map.of("rebuild-structure", "deepseek:deepseek-flash"), key -> null))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("dich", "deepseek:deepseek-flash"), key -> null))
                .hasMessageContaining("Unknown step");
    }

    @Test
    void shouldIgnoreTheEnvironmentVariablesOfTheOldStepNames() {
        Map<String, String> old = Map.of(
                "TCM_LLM_DEFAULT", "deepseek:deepseek-flash",
                "TCM_LLM_FIX_OCR", "anthropic:claude-sonnet-5-5",
                "TCM_LLM_TEXT_CORRECT", "openai:gpt-4o-mini");

        assertThat(ChatSpecUtils.resolve(Map.of(), old::get).get(StepId.CORRECT_TEXT))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
    }

    @Test
    void shouldStillReadTheOldCleanMarkdownVariableAsTheCorrectTextLlm() {
        Map<String, String> env = Map.of(
                "TCM_LLM_DEFAULT", "deepseek:deepseek-flash",
                "TCM_LLM_CLEAN_MARKDOWN", "openai:gpt-4o-mini");

        var specs = ChatSpecUtils.resolve(Map.of(), env::get);

        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(new LlmSpec(LlmProvider.OPENAI, "gpt-4o-mini"));
        assertThat(specs.get(StepId.TRANSLATE)).isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
    }

    @Test
    void shouldPreferTheNewVariableOverTheOldCleanMarkdownOne() {
        Map<String, String> env = Map.of(
                "TCM_LLM_DEFAULT", "deepseek:deepseek-flash",
                "TCM_LLM_CLEAN_MARKDOWN", "openai:gpt-4o-mini",
                "TCM_LLM_CORRECT_TEXT", "ollama:qwen3");

        assertThat(ChatSpecUtils.resolve(Map.of(), env::get)
                        .get(StepId.CORRECT_TEXT)
                        .provider())
                .isEqualTo(LlmProvider.OLLAMA);
    }

    @Test
    void shouldStillReadTheVariablesOfTheRenamedStepsAsAliases() {
        Map<String, String> env = Map.of(
                "TCM_LLM_DEFAULT", "deepseek:deepseek-flash",
                "TCM_LLM_TRANSLATE_SEGMENTS", "openai:gpt-4o-mini",
                "TCM_LLM_FORMAT_TRANSLATION", "ollama:qwen3");

        var specs = ChatSpecUtils.resolve(Map.of(), env::get);

        assertThat(specs.get(StepId.TRANSLATE)).isEqualTo(new LlmSpec(LlmProvider.OPENAI, "gpt-4o-mini"));
        assertThat(specs.get(StepId.FORMAT_FORMULAS).provider()).isEqualTo(LlmProvider.OLLAMA);
    }

    @Test
    void shouldPreferTheNewVariablesOverTheAliasesOfTheRenamedSteps() {
        Map<String, String> env = Map.of(
                "TCM_LLM_DEFAULT", "deepseek:deepseek-flash",
                "TCM_LLM_TRANSLATE_SEGMENTS", "openai:gpt-4o-mini",
                "TCM_LLM_TRANSLATE", "ollama:qwen3");

        assertThat(ChatSpecUtils.resolve(Map.of(), env::get)
                        .get(StepId.TRANSLATE)
                        .provider())
                .isEqualTo(LlmProvider.OLLAMA);
    }

    @Test
    void shouldRejectAnOverrideGivenUnderTheNameOfARenamedStep() {
        for (var old : new String[] {"translate-segments", "format-translation"}) {
            assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(old, "anthropic:claude-sonnet-5-5"), key -> null))
                    .hasMessageContaining("Unknown step '" + old + "'");
        }
    }

    @Test
    void shouldRejectAnOverrideGivenUnderAnOldStepName() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("fix-ocr", "anthropic:claude-sonnet-5-5"), key -> null))
                .hasMessageContaining("Unknown step 'fix-ocr'");
        assertThatThrownBy(
                        () -> ChatSpecUtils.resolve(Map.of("text-correct", "anthropic:claude-sonnet-5-5"), key -> null))
                .hasMessageContaining("Unknown step 'text-correct'");
    }

    @Test
    void shouldApplyAClaudeEngineSpecOfTheDefaultToTranslateOnly() {
        var models = ChatSpecUtils.models(Map.of("default", "claude-session:opus-5.5@high"), key -> null);

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(models.translateSpec()).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-opus-5-5", "high"));
        assertThat(models.specs().get(StepId.CORRECT_TEXT))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-opus-5-5", "high"));
    }

    @Test
    void shouldReadTheEngineFromTheTranslateSpec() {
        var env = Map.of("TCM_LLM_TRANSLATE", "claude-skill:sonnet");

        var models = ChatSpecUtils.models(Map.of("default", "deepseek:deepseek-flash"), env::get);

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(models.translateSpec()).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "sonnet"));
        assertThat(models.specs().get(StepId.CORRECT_TEXT))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-flash"));
    }

    @Test
    void shouldRejectAnEngineSpecForOtherSteps() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("correct-text", "claude-session:opus"), key -> null))
                .hasMessageContaining("only for translate");
        var env = Map.of("TCM_LLM_CORRECT_TEXT", "claude-skill:sonnet");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), env::get)).hasMessageContaining("only for translate");
    }
}
