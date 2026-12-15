package tungnn.tutor.java.tool.tcmbooktrans.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;

class ChatSpecUtilsTest {

    @Test
    void shouldFallBackToDeepseekWhenNothingIsConfigured() {
        var specs = ChatSpecUtils.resolve(Map.of(), key -> null);

        assertThat(specs.keySet())
                .containsExactlyInAnyOrder(
                        Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS, Step.REFINE_TRANSLATION, Step.FORMAT_TRANSLATION);
        assertThat(specs.values()).allMatch(spec -> spec.equals(new LlmSpec(LlmProvider.DEEPSEEK, null)));
    }

    @Test
    void shouldKeepTheLegacyProviderVariableAsTheDefault() {
        var specs = ChatSpecUtils.resolve(Map.of(), Map.of("DOCTRANS_TRANSLATOR_PROVIDER", "anthropic")::get);

        assertThat(specs.get(Step.CLEAN_MARKDOWN)).isEqualTo(new LlmSpec(LlmProvider.ANTHROPIC, null));
    }

    @Test
    void shouldApplyOptionsBeforeStepVariablesBeforeTheDefault() {
        var env = Map.of(
                "DOCTRANS_LLM_DEFAULT", "ollama:qwen3:8b",
                "DOCTRANS_LLM_TRANSLATE_SEGMENTS", "claude:sonnet",
                "DOCTRANS_LLM_FORMAT_TRANSLATION", "openai");

        var specs = ChatSpecUtils.resolve(
                Map.of("translate-segments", "claude:opus", "clean-markdown", "deepseek"), env::get);

        assertThat(specs.get(Step.TRANSLATE_SEGMENTS)).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CLI, "opus"));
        assertThat(specs.get(Step.CLEAN_MARKDOWN)).isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, null));
        assertThat(specs.get(Step.FORMAT_TRANSLATION)).isEqualTo(new LlmSpec(LlmProvider.OPENAI, null));
        assertThat(specs.get(Step.REFINE_TRANSLATION)).isEqualTo(new LlmSpec(LlmProvider.OLLAMA, "qwen3:8b"));
    }

    @Test
    void shouldRejectStepsWithoutAnLlm() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("rebuild-structure", "deepseek"), key -> null))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("dich", "deepseek"), key -> null))
                .hasMessageContaining("Unknown step");
    }

    @Test
    void shouldIgnoreTheEnvironmentVariablesOfTheOldStepNames() {
        Map<String, String> old = Map.of("DOCTRANS_LLM_FIX_OCR", "anthropic", "DOCTRANS_LLM_TEXT_CORRECT", "openai");

        assertThat(ChatSpecUtils.resolve(Map.of(), old::get).get(Step.CLEAN_MARKDOWN))
                .isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, null));
    }

    @Test
    void shouldRejectAnOverrideGivenUnderAnOldStepName() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("fix-ocr", "anthropic"), key -> null))
                .hasMessageContaining("Unknown step 'fix-ocr'");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("text-correct", "anthropic"), key -> null))
                .hasMessageContaining("Unknown step 'text-correct'");
    }

    @Test
    void shouldApplyAClaudeEngineSpecOfTheDefaultToTranslateSegmentsOnly() {
        var models = ChatSpecUtils.models(Map.of("default", "claude-session:opus-5.5:high"), key -> null);

        assertThat(models.engine()).isEqualTo(TranslateEngine.CLAUDE_SESSION);
        assertThat(models.translateSpec()).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CLI, "claude-opus-5-5", "high"));
        assertThat(models.specs().get(Step.CLEAN_MARKDOWN))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CLI, "claude-opus-5-5", "high"));
    }

    @Test
    void shouldReadTheEngineFromTheTranslateSegmentsSpec() {
        var env = Map.of("DOCTRANS_LLM_TRANSLATE_SEGMENTS", "claude-skill:sonnet");

        var models = ChatSpecUtils.models(Map.of("default", "deepseek"), env::get);

        assertThat(models.engine()).isEqualTo(TranslateEngine.CLAUDE_SKILL);
        assertThat(models.translateSpec()).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CLI, "sonnet"));
        assertThat(models.specs().get(Step.CLEAN_MARKDOWN)).isEqualTo(new LlmSpec(LlmProvider.DEEPSEEK, null));
        assertThat(ChatSpecUtils.models(Map.of(), key -> null).engine()).isEqualTo(TranslateEngine.LLM);
    }

    @Test
    void shouldRejectAnEngineSpecForOtherSteps() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("clean-markdown", "claude-session"), key -> null))
                .hasMessageContaining("only for translate-segments");
        var env = Map.of("DOCTRANS_LLM_CLEAN_MARKDOWN", "claude-skill");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), env::get))
                .hasMessageContaining("only for translate-segments");
    }
}
