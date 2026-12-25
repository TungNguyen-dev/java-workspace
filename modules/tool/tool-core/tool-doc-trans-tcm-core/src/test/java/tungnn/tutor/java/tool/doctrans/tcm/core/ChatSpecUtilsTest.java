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
                "TCM_LLM_TRANSLATE_PROVIDER", "claude-cli",
                "TCM_LLM_TRANSLATE_MODEL", "claude-sonnet-5.6",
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
                "TCM_LLM_TRANSLATE_PROVIDER", "claude-cli",
                "TCM_LLM_TRANSLATE_MODEL", "claude-sonnet-5.6",
                "TCM_LLM_FORMAT_FORMULAS_PROVIDER", "google-genai",
                "TCM_LLM_FORMAT_FORMULAS_MODEL", "gemini-3.6-flash");

        var specs = ChatSpecUtils.resolve(
                StepLlmOptions.NONE
                        .withStep(StepId.TRANSLATE, new LlmOptions("claude-cli", "claude-opus-5.6", "high", null))
                        .withStep(StepId.CORRECT_TEXT, of("deepseek", "deepseek-v4-flash")),
                env::get);

        assertThat(specs.get(StepId.TRANSLATE))
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_OPUS_5_6, LlmEffort.HIGH, null));
        assertThat(specs.get(StepId.CORRECT_TEXT)).isEqualTo(DEEPSEEK);
        assertThat(specs.get(StepId.FORMAT_FORMULAS)).isEqualTo(GEMINI);
        assertThat(specs.get(StepId.REFINE_TRANSLATION))
                .isEqualTo(new LlmSettings(LlmProvider.OLLAMA, LlmModel.QWEN3_4B));
    }

    @Test
    void shouldLetAStepChangeOnlyTheEffortOfTheDefault() {
        var defaults = new LlmOptions("claude-cli", "claude-sonnet-5.6", "low", null);

        var specs = ChatSpecUtils.resolve(
                StepLlmOptions.NONE
                        .withDefaults(defaults)
                        .withStep(StepId.TRANSLATE, new LlmOptions(null, null, "high", null)),
                key -> null);

        assertThat(specs.get(StepId.TRANSLATE).effort()).isEqualTo(LlmEffort.HIGH);
        assertThat(specs.get(StepId.CORRECT_TEXT).effort()).isEqualTo(LlmEffort.LOW);
        assertThat(specs.get(StepId.TRANSLATE).model()).isEqualTo(LlmModel.CLAUDE_SONNET_5_6);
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
    void shouldSelectTheSessionForTranslate() {
        var models = ChatSpecUtils.models(
                StepLlmOptions.NONE.withDefaults(new LlmOptions("claude-cli", "claude-opus-5.6", "high", null)),
                key -> null,
                null,
                true);
        var claude = new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_OPUS_5_6, LlmEffort.HIGH, null);

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(models.translateSpec()).isEqualTo(claude);
        assertThat(models.specs().get(StepId.CORRECT_TEXT)).isEqualTo(claude);
    }

    @Test
    void shouldReadTheProviderFromTheTranslateVariablesAndTheSkillFromTheArgument() {
        var env = Map.of(
                "TCM_LLM_TRANSLATE_PROVIDER", "claude-cli",
                "TCM_LLM_TRANSLATE_MODEL", "claude-sonnet-5.6",
                "TCM_CLAUDE_SKILL", "from-env");

        var models = ChatSpecUtils.models(
                StepLlmOptions.NONE.withDefaults(of("deepseek", "deepseek-v4-flash")),
                env::get,
                "dich-sach-dong-y",
                false);

        assertThat(models.engine()).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(models.translateSkill()).isEqualTo("dich-sach-dong-y");
        assertThat(models.translateSpec())
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_SONNET_5_6));
        assertThat(models.specs().get(StepId.CORRECT_TEXT)).isEqualTo(DEEPSEEK);
    }

    @Test
    void shouldSelectTheSkillByTheVariableOnlyForTheClaudeCli() {
        var env = Map.of("TCM_CLAUDE_SKILL", "dich");
        var claude = StepLlmOptions.NONE.withDefaults(of("claude-cli", "claude-sonnet-5.6"));
        var deepSeek = StepLlmOptions.NONE.withDefaults(of("deepseek", "deepseek-v4-flash"));

        assertThat(ChatSpecUtils.models(claude, env::get, null, false).engine())
                .isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(ChatSpecUtils.models(claude, env::get, null, true).engine())
                .isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(ChatSpecUtils.models(deepSeek, env::get, null, false).engine())
                .isEqualTo(TranslationEngine.LLM);
        assertThat(ChatSpecUtils.models(claude, key -> null, null, false).engine())
                .isEqualTo(TranslationEngine.LLM);
    }

    @Test
    void shouldRejectASkillOrASessionWithoutTheClaudeCli() {
        var deepSeek = StepLlmOptions.NONE.withDefaults(of("deepseek", "deepseek-v4-flash"));

        assertThatThrownBy(() -> ChatSpecUtils.models(deepSeek, key -> null, "dich", false))
                .hasMessageContaining("A skill needs the claude-cli provider");
        assertThatThrownBy(() -> ChatSpecUtils.models(deepSeek, key -> null, null, true))
                .hasMessageContaining("A Claude session needs the claude-cli provider");
    }

    @Test
    void shouldRejectASkillTogetherWithASession() {
        var claude = StepLlmOptions.NONE.withDefaults(of("claude-cli", "claude-sonnet-5.6"));

        assertThatThrownBy(() -> ChatSpecUtils.models(claude, key -> null, "dich", true))
                .hasMessageContaining("cannot be used together");
    }
}
