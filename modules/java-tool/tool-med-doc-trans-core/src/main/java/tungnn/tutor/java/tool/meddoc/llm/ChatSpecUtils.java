package tungnn.tutor.java.tool.meddoc.llm;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.meddoc.core.Step;

public final class ChatSpecUtils {

    public static final String DEFAULT_KEY = "default";
    public static final String ENV_DEFAULT = "DOCTRANS_LLM_DEFAULT";
    public static final String ENV_STEP_PREFIX = "DOCTRANS_LLM_";
    public static final String ENV_LEGACY_PROVIDER = "DOCTRANS_TRANSLATOR_PROVIDER";
    public static final int DEFAULT_CLAUDE_CLI_CONCURRENCY = LlmChatUtils.DEFAULT_CLAUDE_CLI_CONCURRENCY;
    public static final String CLAUDE_CLI_CONCURRENCY_ENV = LlmChatUtils.CLAUDE_CLI_CONCURRENCY_ENV;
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
        var byName = canonicalKeys(overrides);
        var defaultSpec = LlmSpec.parse(firstNonBlank(
                byName.get(DEFAULT_KEY), env.apply(ENV_DEFAULT), env.apply(ENV_LEGACY_PROVIDER), FALLBACK));
        var specs = new EnumMap<Step, LlmSpec>(Step.class);
        for (var step : Step.values()) {
            if (step.usesLlm()) {
                var configured = firstNonBlank(
                        byName.get(step.cliName()),
                        env.apply(ENV_STEP_PREFIX + step.envName()),
                        step.aliasEnvName()
                                .map(name -> env.apply(ENV_STEP_PREFIX + name))
                                .orElse(null));
                specs.put(step, configured == null ? defaultSpec : LlmSpec.parse(configured));
            }
        }
        return specs;
    }

    public static StepChat create(LlmSpec spec, UnaryOperator<String> env) {
        var configured = LlmChatUtils.create(spec, env);
        return new StepChat(configured.chat(), configured.maxConcurrency(), configured.claude(), configured.label());
    }

    public static int claudeCliConcurrency(UnaryOperator<String> env) {
        return LlmChatUtils.claudeCliConcurrency(env);
    }

    private static Map<String, String> canonicalKeys(Map<String, String> overrides) {
        var result = new HashMap<String, String>();
        overrides.forEach((key, value) -> {
            if (DEFAULT_KEY.equals(key)) {
                result.put(key, value);
                return;
            }
            var name = Step.byCliName(key).cliName();
            // the current name wins when the old alias is given as well
            if (name.equals(key.strip().toLowerCase(Locale.ROOT))) {
                result.put(name, value);
            } else {
                result.putIfAbsent(name, value);
            }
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
