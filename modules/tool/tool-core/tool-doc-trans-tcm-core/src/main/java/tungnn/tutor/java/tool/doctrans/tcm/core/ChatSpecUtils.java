package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.ClaudeSkillTranslator;

public final class ChatSpecUtils {

    public static final String DEFAULT_KEY = "default";
    public static final String ENV_DEFAULT = "TCM_LLM_DEFAULT";
    public static final String ENV_STEP_PREFIX = "TCM_LLM_";
    public static final String ENV_DEV_DESK_DEFAULT = "DEV_DESK_DEFAULT";

    private ChatSpecUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static Map<StepId, LlmSettings> resolve(StepLlmOptions overrides, UnaryOperator<String> env) {
        return models(overrides, env, null, false).specs();
    }

    public static StepModels models(
            StepLlmOptions overrides, UnaryOperator<String> env, String skill, boolean claudeSession) {
        requireNoLegacy(env);
        var inherited = LlmSettings.fromEnv(env, ENV_DEV_DESK_DEFAULT);
        inherited = LlmSettings.fromEnv(env, ENV_DEFAULT, inherited);
        var defaults = resolve(overrides.defaults(), inherited);
        var specs = new EnumMap<StepId, LlmSettings>(StepId.class);
        var engine = TranslationEngine.LLM;
        String translateSkill = null;
        for (var step : StepId.values()) {
            if (!step.usesLlm()) {
                continue;
            }
            var prefix = ENV_STEP_PREFIX + step.envName();
            var override = overrides.forStep(step);
            var settings = resolve(override, LlmSettings.fromEnv(env, prefix, defaults));
            if (settings == null) {
                throw noLlm(step);
            }
            if (step == StepId.TRANSLATE) {
                if (skill != null && !skill.isBlank()) {
                    translateSkill = skill.strip();
                }
                engine = engineOf(settings, env, translateSkill, claudeSession);
            }
            specs.put(step, settings);
        }
        return new StepModels(specs, engine, translateSkill);
    }

    private static TranslationEngine engineOf(
            LlmSettings translate, UnaryOperator<String> env, String skill, boolean claudeSession) {
        if (skill != null && claudeSession) {
            throw new IllegalArgumentException(
                    "A skill (--skill, Skill name) and a Claude session (--claude-session, Claude session) cannot be"
                            + " used together");
        }
        var claudeCli = translate.provider() == LlmProvider.CLAUDE_CLI;
        if (!claudeCli && (skill != null || claudeSession)) {
            throw new IllegalArgumentException((skill != null ? "A skill" : "A Claude session")
                    + " needs the "
                    + LlmProvider.CLAUDE_CLI.cliName()
                    + " provider for "
                    + StepId.TRANSLATE.cliName());
        }
        if (skill != null) {
            return TranslationEngine.CLAUDE_SKILL;
        }
        if (claudeSession) {
            return TranslationEngine.CLAUDE_SESSION;
        }
        // the variable may stay set while another provider is used, so it only counts for the Claude CLI
        var envSkill = env.apply(ClaudeSkillTranslator.SKILL_ENV);
        return claudeCli && envSkill != null && !envSkill.isBlank()
                ? TranslationEngine.CLAUDE_SKILL
                : TranslationEngine.LLM;
    }

    private static LlmSettings resolve(LlmOptions override, LlmSettings fallback) {
        return fallback == null ? override.settings() : override.settings(fallback);
    }

    private static void requireNoLegacy(UnaryOperator<String> env) {
        var replacement = "<name>_PROVIDER, <name>_MODEL, <name>_EFFORT and <name>_TEMPERATURE";
        LlmSettings.requireNoLegacy(env, ENV_DEFAULT, ENV_DEFAULT + "_PROVIDER, _MODEL, _EFFORT, _TEMPERATURE");
        for (var step : StepId.values()) {
            if (step.usesLlm()) {
                LlmSettings.requireNoLegacy(
                        env,
                        ENV_STEP_PREFIX + step.envName(),
                        ENV_STEP_PREFIX + step.envName() + "_PROVIDER, _MODEL, _EFFORT, _TEMPERATURE");
            }
        }
        LlmSettings.requireNoLegacy(env, "CLAUDE_CLI_EFFORT", "the effort of " + replacement);
        LlmSettings.requireNoLegacy(env, "TCM_CLAUDE_SKILL_EFFORT", "the effort of " + replacement);
    }

    private static IllegalArgumentException noLlm(StepId step) {
        return new IllegalArgumentException("No LLM is configured for "
                + step.cliName()
                + ". Set "
                + ENV_DEV_DESK_DEFAULT
                + "_PROVIDER and "
                + ENV_DEV_DESK_DEFAULT
                + "_MODEL (or "
                + ENV_STEP_PREFIX
                + step.envName()
                + "_PROVIDER and _MODEL), or pass --provider and --model");
    }

    public static ConfiguredChat create(LlmSettings settings, UnaryOperator<String> env) {
        return LlmChatUtils.create(settings, env);
    }
}
