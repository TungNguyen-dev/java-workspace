package tungnn.tutor.java.tool.tcmbooktrans.llm;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;

public final class ChatSpecUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(ChatSpecUtils.class);
    private static final Map<String, Step> RENAMED_ENV = Map.of(
            "TEXT_CORRECT", Step.CLEAN_MARKDOWN,
            "FIX_OCR", Step.CLEAN_MARKDOWN,
            "TRANSLATE", Step.TRANSLATE_SEGMENTS,
            "POLISH_TARGET", Step.REFINE_TRANSLATION,
            "FORMAT_TARGET", Step.FORMAT_TRANSLATION);

    public static final String DEFAULT_KEY = "default";
    public static final String ENV_DEFAULT = "DOCTRANS_LLM_DEFAULT";
    public static final String ENV_STEP_PREFIX = "DOCTRANS_LLM_";
    public static final String ENV_LEGACY_PROVIDER = "DOCTRANS_TRANSLATOR_PROVIDER";
    public static final String SESSION_MODEL_ENV = "MEDDOC_CLAUDE_SESSION_MODEL";
    public static final String SESSION_EFFORT_ENV = "MEDDOC_CLAUDE_SESSION_EFFORT";
    private static final String FALLBACK = "deepseek";

    private ChatSpecUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static void checkOverride(String key, String spec) {
        if (!DEFAULT_KEY.equals(key)) {
            var step = Step.byCliName(key);
            if (!step.usesLlm()) {
                throw new IllegalArgumentException("Step '" + key + "' does not use an LLM");
            }
        }
        LlmSpec.parse(spec);
    }

    public static Map<Step, LlmSpec> resolve(Map<String, String> overrides, UnaryOperator<String> env) {
        overrides.forEach(ChatSpecUtils::checkOverride);
        warnAboutRenamedVariables(env);
        var byName = canonicalKeys(overrides);
        var defaultSpec = LlmSpec.parse(firstNonBlank(
                byName.get(DEFAULT_KEY), env.apply(ENV_DEFAULT), env.apply(ENV_LEGACY_PROVIDER), FALLBACK));
        var specs = new EnumMap<Step, LlmSpec>(Step.class);
        for (var step : Step.values()) {
            if (step.usesLlm()) {
                var configured = firstNonBlank(
                        byName.get(step.cliName()),
                        env.apply(ENV_STEP_PREFIX + step.envName()));
                specs.put(step, configured == null ? defaultSpec : LlmSpec.parse(configured));
            }
        }
        return specs;
    }

    private static void warnAboutRenamedVariables(UnaryOperator<String> env) {
        RENAMED_ENV.forEach((old, step) -> {
            if (firstNonBlank(env.apply(ENV_STEP_PREFIX + old)) != null) {
                LOGGER.warn(
                        "{} is ignored because the step was renamed, set {} instead",
                        ENV_STEP_PREFIX + old,
                        ENV_STEP_PREFIX + step.envName());
            }
        });
    }

    public static ConfiguredChat create(LlmSpec spec, UnaryOperator<String> env) {
        return LlmChatUtils.create(spec, env);
    }

    public static ClaudeCliOptions claudeSessionOptions(UnaryOperator<String> env, String model, String effort) {
        var options = ClaudeCliOptions.fromEnv(env);
        var chosenModel = model != null && !model.isBlank() ? model : env.apply(SESSION_MODEL_ENV);
        var chosenEffort = effort != null && !effort.isBlank() ? effort : env.apply(SESSION_EFFORT_ENV);
        return options.withModel(chosenModel).withEffort(chosenEffort);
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
