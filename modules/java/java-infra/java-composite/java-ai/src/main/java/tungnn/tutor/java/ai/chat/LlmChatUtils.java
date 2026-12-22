package tungnn.tutor.java.ai.chat;

import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.ProviderExtraKeys;

public final class LlmChatUtils {

    public static final int DEFAULT_CLAUDE_CLI_CONCURRENCY = 2;
    public static final String DEFAULT_CLAUDE_CLI_EFFORT = "medium";
    public static final String CLAUDE_CLI_CONCURRENCY_ENV = "CLAUDE_CLI_CONCURRENCY";

    private LlmChatUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static ConfiguredChat create(LlmSettings settings, UnaryOperator<String> env) {
        var provider = settings.provider();
        var chat = new LlmClientChat(LlmClientUtils.create(settings, env));
        var concurrency = provider.isClaudeCli() ? claudeCliConcurrency(env) : null;
        var label = chat.label();
        if (provider.isClaudeCli()) {
            var effort = settings.effort() == null
                    ? DEFAULT_CLAUDE_CLI_EFFORT
                    : settings.effort().key();
            label = label + ":" + effort;
        }
        return new ConfiguredChat(chat, concurrency, provider.isClaude(), label);
    }

    public static String endpointOf(LlmSettings settings, UnaryOperator<String> env) {
        // tells apart the servers that can answer for one provider and model name
        var provider = settings.provider();
        var baseUrl = provider.baseUrlEnv()
                .map(env)
                .filter(value -> !value.isBlank())
                .map(String::strip)
                .or(provider::defaultBaseUrl)
                .orElse("");
        var location = Stream.of(ProviderExtraKeys.PROJECT, ProviderExtraKeys.LOCATION, ProviderExtraKeys.REGION)
                .map(key -> provider.extraEnv().get(key))
                .map(name -> name == null ? null : env.apply(name))
                .map(value -> value == null ? "" : value.strip())
                .collect(Collectors.joining("|"));
        return baseUrl + "|" + location;
    }

    public static String specKey(LlmSettings settings, UnaryOperator<String> env) {
        return settings + "|" + endpointOf(settings, env);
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
}
