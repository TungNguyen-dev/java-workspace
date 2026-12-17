package tungnn.tutor.java.tool.tcmbooktrans.util;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;

public final class ChatSpecUtils {

    public static final String DEFAULT_KEY = "default";
    public static final String ENV_DEFAULT = "TCM_LLM_DEFAULT";
    public static final String ENV_STEP_PREFIX = "TCM_LLM_";
    public static final String LEGACY_STEP_PREFIX = "DOCTRANS_LLM_";
    public static final String ENV_DEFAULT_MODEL = "DEV_DESK_DEFAULT_MODEL";
    public static final String ENV_LEGACY_PROVIDER = "DOCTRANS_TRANSLATOR_PROVIDER";
    public static final String LEGACY_DEFAULT_MODEL = "DOCTRANS_TRANSLATOR_MODEL";
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatSpecUtils.class);
    private static final Map<String, Step> RENAMED_ENV = Map.of(
            "CLEAN_MARKDOWN", Step.CORRECT_TEXT,
            "TEXT_CORRECT", Step.CORRECT_TEXT,
            "FIX_OCR", Step.CORRECT_TEXT,
            "TRANSLATE", Step.TRANSLATE,
            "POLISH_TARGET", Step.REFINE_TRANSLATION,
            "FORMAT_TARGET", Step.FORMAT_FORMULAS,
            "TRANSLATE_SEGMENTS", Step.TRANSLATE,
            "FORMAT_TRANSLATION", Step.FORMAT_FORMULAS);
    private static final Map<String, Step> ALIASED_ENV = Map.of(
            "CLEAN_MARKDOWN", Step.CORRECT_TEXT,
            "TRANSLATE_SEGMENTS", Step.TRANSLATE,
            "FORMAT_TRANSLATION", Step.FORMAT_FORMULAS);
    private static final List<String> ENGINE_ENV = List.of(
            "MEDDOC_TRANSLATE_ENGINE",
            "MEDDOC_CLAUDE_SKILL_MODEL",
            "MEDDOC_CLAUDE_SKILL_EFFORT",
            "MEDDOC_CLAUDE_SESSION_MODEL",
            "MEDDOC_CLAUDE_SESSION_EFFORT");
    private static final List<String> REMOVED_ENV =
            List.of(ENV_LEGACY_PROVIDER, "CLAUDE_CLI_MODEL", "DOCTRANS_CLAUDE_SKILL_MODEL");

    private ChatSpecUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static void checkOverride(String key, String spec) {
        var step = DEFAULT_KEY.equals(key) ? null : Step.byCliName(key);
        if (step != null && !step.usesLlm()) {
            throw new IllegalArgumentException("Step '" + key + "' does not use an LLM");
        }
        if (step != null && step != Step.TRANSLATE && TranslateEngine.isEngineSpec(spec)) {
            throw new IllegalArgumentException("'" + spec + "' is only for " + Step.TRANSLATE.cliName());
        }
        TranslateEngine.claudeSpec(spec);
    }

    public static Map<Step, LlmSpec> resolve(Map<String, String> overrides, UnaryOperator<String> env) {
        return models(overrides, env).specs();
    }

    public static StepModels models(Map<String, String> overrides, UnaryOperator<String> env) {
        overrides.forEach(ChatSpecUtils::checkOverride);
        warnAboutRenamedVariables(env);
        var byName = canonicalKeys(overrides);
        var defaultRaw =
                firstNonBlank(byName.get(DEFAULT_KEY), env.apply(ENV_DEFAULT), env.apply(ENV_DEFAULT_MODEL));
        var specs = new EnumMap<Step, LlmSpec>(Step.class);
        var engine = TranslateEngine.LLM;
        for (var step : Step.values()) {
            if (!step.usesLlm()) {
                continue;
            }
            var configured = firstNonBlank(
                    byName.get(step.cliName()), env.apply(ENV_STEP_PREFIX + step.envName()), aliasedValue(step, env));
            if (step == Step.TRANSLATE) {
                var raw = configured == null ? requireDefault(defaultRaw, step) : configured;
                engine = TranslateEngine.ofSpec(raw);
                specs.put(step, TranslateEngine.claudeSpec(raw));
                continue;
            }
            if (configured != null && TranslateEngine.isEngineSpec(configured)) {
                throw new IllegalArgumentException(
                        ENV_STEP_PREFIX + step.envName() + "=" + configured + " is only for translate");
            }
            specs.put(
                    step,
                    configured == null
                            ? TranslateEngine.claudeSpec(requireDefault(defaultRaw, step))
                            : LlmSpec.parse(configured));
        }
        return new StepModels(specs, engine);
    }

    private static String aliasedValue(Step step, UnaryOperator<String> env) {
        for (var alias : ALIASED_ENV.entrySet()) {
            var value = alias.getValue() == step ? firstNonBlank(env.apply(ENV_STEP_PREFIX + alias.getKey())) : null;
            if (value != null) {
                LOGGER.warn(
                        "{} is deprecated, set {} instead",
                        ENV_STEP_PREFIX + alias.getKey(),
                        ENV_STEP_PREFIX + step.envName());
                return value;
            }
        }
        return null;
    }

    private static String requireDefault(String defaultRaw, Step step) {
        if (defaultRaw == null) {
            throw new IllegalArgumentException("No LLM is configured for " + step.cliName() + ". Set "
                    + ENV_STEP_PREFIX + step.envName() + " or " + ENV_DEFAULT_MODEL
                    + " to <provider>:<model>[:<effort>], or pass --llm " + step.cliName() + "=<provider>:<model>");
        }
        return defaultRaw;
    }

    private static void warnAboutRenamedVariables(UnaryOperator<String> env) {
        for (var name : REMOVED_ENV) {
            if (firstNonBlank(env.apply(name)) != null) {
                LOGGER.warn("{} is ignored, write the model in the spec: {}=<provider>:<model>", name, ENV_DEFAULT_MODEL);
            }
        }
        RENAMED_ENV.forEach((old, step) -> {
            for (var prefix : List.of(LEGACY_STEP_PREFIX, ENV_STEP_PREFIX)) {
                var honoured =
                        ENV_STEP_PREFIX.equals(prefix) && (ALIASED_ENV.containsKey(old) || old.equals(step.envName()));
                if (!honoured && firstNonBlank(env.apply(prefix + old)) != null) {
                    LOGGER.warn(
                            "{} is ignored because the step was renamed, set {} instead",
                            prefix + old,
                            ENV_STEP_PREFIX + step.envName());
                }
            }
        });
        if (firstNonBlank(env.apply(LEGACY_DEFAULT_MODEL)) != null) {
            LOGGER.warn("{} is ignored, set {} instead", LEGACY_DEFAULT_MODEL, ENV_DEFAULT_MODEL);
        }
        if (firstNonBlank(env.apply(LEGACY_STEP_PREFIX + "DEFAULT")) != null) {
            LOGGER.warn("{} is ignored, set {} instead", LEGACY_STEP_PREFIX + "DEFAULT", ENV_DEFAULT);
        }
        for (var step : Step.values()) {
            if (step.usesLlm() && firstNonBlank(env.apply(LEGACY_STEP_PREFIX + step.envName())) != null) {
                LOGGER.warn(
                        "{} is ignored, set {} instead",
                        LEGACY_STEP_PREFIX + step.envName(),
                        ENV_STEP_PREFIX + step.envName());
            }
        }
        for (var name : ENGINE_ENV) {
            if (firstNonBlank(env.apply(name)) != null) {
                LOGGER.warn(
                        "{} is ignored, set {}=<claude-skill|claude-session>:model[:effort] instead",
                        name,
                        ENV_STEP_PREFIX + Step.TRANSLATE.envName());
            }
        }
    }

    public static ConfiguredChat create(LlmSpec spec, UnaryOperator<String> env) {
        return LlmChatUtils.create(spec, env);
    }

    public static ClaudeCliOptions claudeSessionOptions(UnaryOperator<String> env, String model, String effort) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("claude-session needs a model: claude-session:<model>[:<effort>]");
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
            result.put(Step.byCliName(key).cliName(), value);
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
