package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;

class ChatSpecUtilsTest {

    private static final LlmSpec DEEPSEEK = new LlmSpec(LlmProvider.DEEPSEEK, "deepseek-v4-flash");
    private static final LlmSpec GEMINI = new LlmSpec(LlmProvider.GOOGLE_GENAI, "gemini-3.6-flash");

    @Test
    void shouldRequireAModelWhenNothingIsConfigured() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), key -> null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DEV_DESK_DEFAULT_MODEL")
                .hasMessageContaining("<model-key>");
    }

    @Test
    void shouldReadTheDefaultFromTheModelVariable() {
        var env = Map.of("DEV_DESK_DEFAULT_MODEL", "gemini-3.6-flash");

        var specs = ChatSpecUtils.resolve(Map.of(), env::get);

        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(GEMINI);
    }

    @Test
    void shouldRejectADefaultThatIsNotAModelKey() {
        var unknown = Map.of("DEV_DESK_DEFAULT_MODEL", "deepseek");
        var spec = Map.of("DEV_DESK_DEFAULT_MODEL", "deepseek:deepseek-v4-flash");

        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), unknown::get))
                .hasMessageContaining("Unknown LLM model 'deepseek'");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), spec::get)).hasMessageContaining("provider:model");
    }

    @Test
    void shouldNotNeedADefaultWhenEveryStepHasItsOwnLlm() {
        var env = Map.of(
                "TCM_LLM_CORRECT_TEXT", "deepseek-v4-flash",
                "TCM_LLM_TRANSLATE", "claude-chat-sonnet-5.5",
                "TCM_LLM_REFINE_TRANSLATION", "deepseek-v4-flash",
                "TCM_LLM_FORMAT_FORMULAS", "deepseek-v4-flash");

        assertThat(ChatSpecUtils.resolve(Map.of(), env::get)).hasSize(4);
    }

    @Test
    void shouldApplyOptionsBeforeStepVariablesBeforeTheDefault() {
        var env = Map.of(
                "TCM_LLM_DEFAULT", "ollama-qwen3-4b",
                "TCM_LLM_TRANSLATE", "claude-chat-sonnet-5.5",
                "TCM_LLM_FORMAT_FORMULAS", "gemini-3.6-flash");

        var specs = ChatSpecUtils.resolve(
                Map.of("translate", "claude-chat-opus-5.5@high", "correct-text", "deepseek-v4-flash"), env::get);

        assertThat(specs.get(StepId.TRANSLATE))
                .isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-opus-5-5", "high"));
        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(DEEPSEEK);
        assertThat(specs.get(StepId.FORMAT_FORMULAS)).isEqualTo(GEMINI);
        assertThat(specs.get(StepId.REFINE_TRANSLATION)).isEqualTo(new LlmSpec(LlmProvider.OLLAMA, "qwen3:4b"));
    }

    @Test
    void shouldRejectStepsWithoutAnLlm() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("rebuild-structure", "deepseek-v4-flash"), key -> null))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("dich", "deepseek-v4-flash"), key -> null))
                .hasMessageContaining("Unknown step");
    }

    @Test
    void shouldIgnoreTheEnvironmentVariablesOfTheOldStepNames() {
        Map<String, String> old = Map.of(
                "TCM_LLM_DEFAULT", "deepseek-v4-flash",
                "TCM_LLM_FIX_OCR", "anthropic-sonnet-5.5",
                "TCM_LLM_TEXT_CORRECT", "gemini-3.6-flash");

        assertThat(ChatSpecUtils.resolve(Map.of(), old::get).get(StepId.CORRECT_TEXT))
                .isEqualTo(DEEPSEEK);
    }

    @Test
    void shouldRejectAnOverrideGivenUnderTheNameOfARenamedStep() {
        for (var old : new String[] {"translate-segments", "format-translation"}) {
            assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(old, "anthropic-sonnet-5.5"), key -> null))
                    .hasMessageContaining("Unknown step '" + old + "'");
        }
    }

    @Test
    void shouldRejectAnOverrideGivenUnderAnOldStepName() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("fix-ocr", "anthropic-sonnet-5.5"), key -> null))
                .hasMessageContaining("Unknown step 'fix-ocr'");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("text-correct", "anthropic-sonnet-5.5"), key -> null))
                .hasMessageContaining("Unknown step 'text-correct'");
    }

    @Test
    void shouldApplyAClaudeEngineKeyOfTheDefaultToTranslateOnly() {
        var models = ChatSpecUtils.models(Map.of("default", "claude-session-opus-5.5@high"), key -> null);
        var chat = new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-opus-5-5", "high");

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(models.translateSpec()).isEqualTo(chat);
        assertThat(models.specs().get(StepId.CORRECT_TEXT)).isEqualTo(chat);
    }

    @Test
    void shouldReadTheEngineAndSkillFromTheTranslateKey() {
        var env = Map.of("TCM_LLM_TRANSLATE", "claude-skill-sonnet-5.5/dich-sach-dong-y");

        var models = ChatSpecUtils.models(Map.of("default", "deepseek-v4-flash"), env::get);

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(models.translateSkill()).isEqualTo("dich-sach-dong-y");
        assertThat(models.translateSpec()).isEqualTo(new LlmSpec(LlmProvider.CLAUDE_CHAT, "claude-sonnet-5-5"));
        assertThat(models.specs().get(StepId.CORRECT_TEXT)).isEqualTo(DEEPSEEK);
    }

    @Test
    void shouldRejectAnEngineKeyForOtherSteps() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of("correct-text", "claude-session-opus-5.5"), key -> null))
                .hasMessageContaining("only for translate");
        var env = Map.of("TCM_LLM_CORRECT_TEXT", "claude-skill-sonnet-5.5");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(Map.of(), env::get)).hasMessageContaining("only for translate");
    }
}
