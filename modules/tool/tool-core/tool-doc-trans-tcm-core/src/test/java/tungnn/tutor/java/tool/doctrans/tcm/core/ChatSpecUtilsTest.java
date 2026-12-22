package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

class ChatSpecUtilsTest {

    private static final LlmSettings DEEPSEEK = new LlmSettings(LlmProvider.DEEPSEEK, LlmModel.DEEPSEEK_V4_FLASH);
    private static final LlmSettings GEMINI = new LlmSettings(LlmProvider.GOOGLE_GENAI, LlmModel.GEMINI_3_6_FLASH);

    private static LlmOptions of(String provider, String model) {
        return new LlmOptions(provider, model, null, null);
    }

    @Test
    void shouldRequireAModelWhenNothingIsConfigured() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, key -> null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DEV_DESK_DEFAULT_PROVIDER")
                .hasMessageContaining("--provider");
    }

    @Test
    void shouldReadTheDefaultFromTheDevDeskVariables() {
        var env = Map.of("DEV_DESK_DEFAULT_PROVIDER", "gemini", "DEV_DESK_DEFAULT_MODEL", "gemini-3.6-flash");

        var specs = ChatSpecUtils.resolve(StepLlmOptions.NONE, env::get);

        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(GEMINI);
    }

    @Test
    void shouldRejectAModelWithoutAProviderAndAProviderThatDoesNotRunTheModel() {
        var legacy = Map.of("DEV_DESK_DEFAULT_MODEL", "claude-chat-sonnet-5.5");
        var mismatch = Map.of("DEV_DESK_DEFAULT_PROVIDER", "deepseek", "DEV_DESK_DEFAULT_MODEL", "gemini-3.6-flash");

        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, legacy::get))
                .hasMessageContaining("provider is missing");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, mismatch::get))
                .hasMessageContaining("does not run gemini-3.6-flash");
    }

    @Test
    void shouldNotNeedADefaultWhenEveryStepHasItsOwnLlm() {
        var env = Map.of(
                "TCM_LLM_CORRECT_TEXT_PROVIDER", "deepseek",
                "TCM_LLM_CORRECT_TEXT_MODEL", "deepseek-v4-flash",
                "TCM_LLM_TRANSLATE_PROVIDER", "claude-chat",
                "TCM_LLM_TRANSLATE_MODEL", "claude-sonnet-5.5",
                "TCM_LLM_REFINE_TRANSLATION_PROVIDER", "deepseek",
                "TCM_LLM_REFINE_TRANSLATION_MODEL", "deepseek-v4-flash",
                "TCM_LLM_FORMAT_FORMULAS_PROVIDER", "deepseek",
                "TCM_LLM_FORMAT_FORMULAS_MODEL", "deepseek-v4-flash");

        assertThat(ChatSpecUtils.resolve(StepLlmOptions.NONE, env::get)).hasSize(4);
    }

    @Test
    void shouldApplyOptionsBeforeStepVariablesBeforeTheDefault() {
        var env = Map.of(
                "TCM_LLM_DEFAULT_PROVIDER", "ollama",
                "TCM_LLM_DEFAULT_MODEL", "qwen3-4b",
                "TCM_LLM_TRANSLATE_PROVIDER", "claude-chat",
                "TCM_LLM_TRANSLATE_MODEL", "claude-sonnet-5.5",
                "TCM_LLM_FORMAT_FORMULAS_PROVIDER", "google-genai",
                "TCM_LLM_FORMAT_FORMULAS_MODEL", "gemini-3.6-flash");

        var specs = ChatSpecUtils.resolve(
                StepLlmOptions.NONE
                        .withStep(StepId.TRANSLATE, new LlmOptions("claude-chat", "claude-opus-5.5", "high", null))
                        .withStep(StepId.CORRECT_TEXT, of("deepseek", "deepseek-v4-flash")),
                env::get);

        assertThat(specs.get(StepId.TRANSLATE))
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_OPUS_5_5, LlmEffort.HIGH, null));
        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(DEEPSEEK);
        assertThat(specs.get(StepId.FORMAT_FORMULAS)).isEqualTo(GEMINI);
        assertThat(specs.get(StepId.REFINE_TRANSLATION))
                .isEqualTo(new LlmSettings(LlmProvider.OLLAMA, LlmModel.QWEN3_4B));
    }

    @Test
    void shouldLetAStepChangeOnlyTheEffortOfTheDefault() {
        var defaults = new LlmOptions("claude-chat", "claude-sonnet-5.5", "low", null);

        var specs = ChatSpecUtils.resolve(
                StepLlmOptions.NONE
                        .withDefaults(defaults)
                        .withStep(StepId.TRANSLATE, new LlmOptions(null, null, "high", null)),
                key -> null);

        assertThat(specs.get(StepId.TRANSLATE).effort()).isEqualTo(LlmEffort.HIGH);
        assertThat(specs.get(StepId.CORRECT_TEXT).effort()).isEqualTo(LlmEffort.LOW);
        assertThat(specs.get(StepId.TRANSLATE).model()).isEqualTo(LlmModel.CLAUDE_SONNET_5_5);
    }

    @Test
    void shouldRejectStepsWithoutAnLlm() {
        assertThatThrownBy(() -> StepLlmOptions.NONE.with("rebuild-structure", "model", "x"))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> StepLlmOptions.NONE.with("dich", "model", "x")).hasMessageContaining("Unknown step");
    }

    @Test
    void shouldMergeTheFieldsGivenOneByOneAndStayImmutable() {
        var options = StepLlmOptions.NONE
                .with("default", "provider", "deepseek")
                .with("default", "model", "deepseek-v4-flash")
                .with("translate", "effort", "high")
                .with("translate", "model", "x");

        assertThat(options.defaults()).isEqualTo(of("deepseek", "deepseek-v4-flash"));
        assertThat(options.forStep(StepId.TRANSLATE)).isEqualTo(new LlmOptions(null, "x", "high", null));
        assertThat(options.forStep(StepId.CORRECT_TEXT)).isEqualTo(LlmOptions.NONE);
        assertThatThrownBy(() -> options.steps().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(StepLlmOptions.NONE.steps()).isEmpty();
    }

    @Test
    void shouldRejectTheLegacyVariables() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, Map.of("TCM_LLM_DEFAULT", "x")::get))
                .hasMessageContaining("TCM_LLM_DEFAULT is no longer supported")
                .hasMessageContaining("TCM_LLM_DEFAULT_PROVIDER");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, Map.of("TCM_LLM_TRANSLATE", "x")::get))
                .hasMessageContaining("TCM_LLM_TRANSLATE is no longer supported");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, Map.of("CLAUDE_CLI_EFFORT", "low")::get))
                .hasMessageContaining("CLAUDE_CLI_EFFORT is no longer supported");
        assertThatThrownBy(
                        () -> ChatSpecUtils.resolve(StepLlmOptions.NONE, Map.of("TCM_CLAUDE_SKILL_EFFORT", "low")::get))
                .hasMessageContaining("TCM_CLAUDE_SKILL_EFFORT is no longer supported");
    }

    @Test
    void shouldRejectAnOverrideGivenUnderTheNameOfARenamedStep() {
        for (var old : new String[] {"translate-segments", "format-translation", "fix-ocr", "text-correct"}) {
            assertThatThrownBy(() -> StepLlmOptions.NONE.with(old, "provider", "anthropic"))
                    .hasMessageContaining("Unknown step '" + old + "'");
        }
    }

    @Test
    void shouldApplyAnEngineProviderOfTheDefaultToTranslateOnly() {
        var models = ChatSpecUtils.models(
                StepLlmOptions.NONE.withDefaults(new LlmOptions("claude-session", "claude-opus-5.5", "high", null)),
                key -> null,
                null);
        var chat = new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_OPUS_5_5, LlmEffort.HIGH, null);

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(models.translateSpec().provider()).isEqualTo(LlmProvider.CLAUDE_SESSION);
        assertThat(models.specs().get(StepId.CORRECT_TEXT)).isEqualTo(chat);
    }

    @Test
    void shouldReadTheEngineFromTheTranslateVariablesAndTheSkillFromTheArgument() {
        var env = Map.of(
                "TCM_LLM_TRANSLATE_PROVIDER", "claude-skill",
                "TCM_LLM_TRANSLATE_MODEL", "claude-sonnet-5.5");

        var models = ChatSpecUtils.models(
                StepLlmOptions.NONE.withDefaults(of("deepseek", "deepseek-v4-flash")), env::get, "dich-sach-dong-y");

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(models.translateSkill()).isEqualTo("dich-sach-dong-y");
        assertThat(models.translateSpec())
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_SKILL, LlmModel.CLAUDE_SONNET_5_5));
        assertThat(models.specs().get(StepId.CORRECT_TEXT)).isEqualTo(DEEPSEEK);
    }

    @Test
    void shouldRejectASkillWithoutTheSkillProvider() {
        assertThatThrownBy(() -> ChatSpecUtils.models(
                        StepLlmOptions.NONE.withDefaults(of("deepseek", "deepseek-v4-flash")), key -> null, "dich"))
                .hasMessageContaining("claude-skill provider");
    }

    @Test
    void shouldRejectAnEngineProviderForOtherSteps() {
        assertThatThrownBy(() -> ChatSpecUtils.resolve(
                        StepLlmOptions.NONE.withStep(StepId.CORRECT_TEXT, of("claude-session", "claude-opus-5.5")),
                        key -> null))
                .hasMessageContaining("only for translate");
        var env = Map.of(
                "TCM_LLM_CORRECT_TEXT_PROVIDER", "claude-skill",
                "TCM_LLM_CORRECT_TEXT_MODEL", "claude-sonnet-5.5",
                "DEV_DESK_DEFAULT_PROVIDER", "deepseek",
                "DEV_DESK_DEFAULT_MODEL", "deepseek-v4-flash");
        assertThatThrownBy(() -> ChatSpecUtils.resolve(StepLlmOptions.NONE, env::get))
                .hasMessageContaining("only for translate");
    }
}
