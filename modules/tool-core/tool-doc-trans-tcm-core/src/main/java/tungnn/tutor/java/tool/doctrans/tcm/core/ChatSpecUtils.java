package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;

public final class ChatSpecUtils {

    public static final String DEFAULT_KEY = "default";
    public static final String ENV_DEFAULT = "TCM_LLM_DEFAULT";
    public static final String ENV_STEP_PREFIX = "TCM_LLM_";
    public static final String ENV_DEFAULT_MODEL = "DEV_DESK_DEFAULT_MODEL";    private ChatSpecUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static void checkOverride(String key, String spec) {
        var step = DEFAULT_KEY.equals(key) ? null : StepId.byCliName(key);
        if (step != null && !step.usesLlm()) {
            throw new IllegalArgumentException("Step '" + key + "' does not use an LLM");
        }
        if (step != null && step != StepId.TRANSLATE && TranslationEngine.isEngineSpec(spec)) {
            throw new IllegalArgumentException("'" + spec + "' is only for " + StepId.TRANSLATE.cliName());
        }
        TranslationEngine.claudeSpec(spec);
    }

    public static Map<StepId, LlmSpec> resolve(Map<String, String> overrides, UnaryOperator<String> env) {
        return models(overrides, env).specs();
    }

    public static StepModels models(Map<String, String> overrides, UnaryOperator<String> env) {
        overrides.forEach(ChatSpecUtils::checkOverride);
        var byName = canonicalKeys(overrides);
        var defaultRaw = firstNonBlank(byName.get(DEFAULT_KEY), env.apply(ENV_DEFAULT), env.apply(ENV_DEFAULT_MODEL));
        var specs = new EnumMap<StepId, LlmSpec>(StepId.class);
        var engine = TranslationEngine.LLM;
        String skill = null;
        for (var step : StepId.values()) {
            if (!step.usesLlm()) {
                continue;
            }
            var configured = firstNonBlank(byName.get(step.cliName()), env.apply(ENV_STEP_PREFIX + step.envName()));
            if (step == StepId.TRANSLATE) {
                var raw = configured == null ? requireDefault(defaultRaw, step) : configured;
                engine = TranslationEngine.ofSpec(raw);
                skill = TranslationEngine.skillOf(raw);
                specs.put(step, TranslationEngine.claudeSpec(raw));
                continue;
            }
            if (configured != null && TranslationEngine.isEngineSpec(configured)) {
                throw new IllegalArgumentException(
                        ENV_STEP_PREFIX + step.envName() + "=" + configured + " is only for translate");
            }
            specs.put(
                    step,
                    configured == null
                            ? TranslationEngine.claudeSpec(requireDefault(defaultRaw, step))
                            : LlmSpec.parse(configured));
        }
        return new StepModels(specs, engine, skill);
    }

    private static String requireDefault(String defaultRaw, StepId step) {
        if (defaultRaw == null) {
            throw new IllegalArgumentException("No LLM is configured for "
                    + step.cliName()
                    + ". Set "
                    + ENV_STEP_PREFIX
                    + step.envName()
                    + " or "
                    + ENV_DEFAULT_MODEL
                    + " to <provider>:<model>[@<effort>], or pass --llm "
                    + step.cliName()
                    + "=<provider>:<model>");
        }
        return defaultRaw;
    }

    public static ConfiguredChat create(LlmSpec spec, UnaryOperator<String> env) {
        return LlmChatUtils.create(spec, env);
    }

    public static ClaudeCliOptions claudeSessionOptions(UnaryOperator<String> env, String model, String effort) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("claude-session needs a model: claude-session:<model>[@<effort>]");
        }
        return ClaudeCliOptions.fromEnv(env, model).withEffort(effort);
    }

    private static Map<String, String> canonicalKeys(Map<String, String> overrides) {
        var result = new HashMap<String, String>();
        overrides.forEach((key, value) -> {
            if (DEFAULT_KEY.equals(key)) {
                result.put(key, value);
                return;
            }
            result.put(StepId.byCliName(key).cliName(), value);
        });
        return result;
    }

    private static String firstNonBlank(String... values) {
        for (var value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return null;
    }
}
