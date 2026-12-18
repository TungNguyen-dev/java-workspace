package tungnn.tutor.java.ai.chat;

import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.config.LlmChoice;
import tungnn.tutor.java.ai.config.LlmSpec;

public final class LlmChatUtils {

    public static final int DEFAULT_CLAUDE_CLI_CONCURRENCY = 2;
    public static final String CLAUDE_CLI_CONCURRENCY_ENV = "CLAUDE_CLI_CONCURRENCY";

    private LlmChatUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static ConfiguredChat create(LlmChoice choice, UnaryOperator<String> env) {
        return create(choice.spec(), env);
    }

    public static ConfiguredChat create(LlmSpec spec, UnaryOperator<String> env) {
        var chat = new LlmClientChat(LlmClientUtils.create(spec, env));
        var concurrency = spec.isClaudeCli() ? claudeCliConcurrency(env) : null;
        var label = chat.label();
        if (spec.isClaudeCli()) {
            var effort = effortOf(spec, env);
            label = effort == null ? label : label + ":" + effort;
        }
        return new ConfiguredChat(chat, concurrency, spec.isClaude(), label);
    }

    public static String endpointOf(LlmSpec spec, UnaryOperator<String> env) {
        // tells apart the servers that can answer for one provider and model name
        var provider = spec.provider();
        var baseUrl = provider.baseUrlEnv()
                .map(env)
                .filter(value -> !value.isBlank())
                .map(String::strip)
                .or(provider::defaultBaseUrl)
                .orElse("");
        var location = Stream.of(
                        LlmClientProperties.EXTRA_PROJECT,
                        LlmClientProperties.EXTRA_LOCATION,
                        LlmClientProperties.EXTRA_REGION)
                .map(key -> provider.extraEnv().get(key))
                .map(name -> name == null ? null : env.apply(name))
                .map(value -> value == null ? "" : value.strip())
                .collect(Collectors.joining("|"));
        return baseUrl + "|" + location;
    }

    public static String specKey(LlmSpec spec, UnaryOperator<String> env) {
        return spec + "|" + endpointOf(spec, env);
    }

    public static int claudeCliConcurrency(UnaryOperator<String> env) {
        var raw = env.apply(CLAUDE_CLI_CONCURRENCY_ENV);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CLAUDE_CLI_CONCURRENCY;
        }
        try {
            return Math.max(1, Integer.parseInt(raw.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid value for " + CLAUDE_CLI_CONCURRENCY_ENV + ": '" + raw + "'", e);
        }
    }

    private static String effortOf(LlmSpec spec, UnaryOperator<String> env) {
        var effort = spec.effort() != null
                ? spec.effort()
                : env.apply(spec.provider().extraEnv().get(LlmClientProperties.EXTRA_EFFORT));
        return effort == null || effort.isBlank() ? null : effort.strip();
    }
}
