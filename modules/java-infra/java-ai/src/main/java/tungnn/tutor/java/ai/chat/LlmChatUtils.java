package tungnn.tutor.java.ai.chat;

import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.ai.util.LlmClientUtils;

public final class LlmChatUtils {

    public static final int DEFAULT_CLAUDE_CLI_CONCURRENCY = 2;
    public static final String CLAUDE_CLI_CONCURRENCY_ENV = "DOCTRANS_CLAUDE_CLI_CONCURRENCY";

    private LlmChatUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static ConfiguredChat create(LlmSpec spec, UnaryOperator<String> env) {
        var chat = new LlmClientChat(LlmClientUtils.create(spec, env));
        var concurrency = spec.isClaudeCli() ? claudeCliConcurrency(env) : null;
        var label = chat.label();
        if (spec.isClaudeCli()) {
            var effort = effortOf(spec, env);
            label = effort == null ? label : label + "@" + effort;
        }
        return new ConfiguredChat(chat, concurrency, spec.isClaude(), label);
    }

    public static int claudeCliConcurrency(UnaryOperator<String> env) {
        var raw = env.apply(CLAUDE_CLI_CONCURRENCY_ENV);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CLAUDE_CLI_CONCURRENCY;
        }
        try {
            return Math.max(1, Integer.parseInt(raw.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid value for " + CLAUDE_CLI_CONCURRENCY_ENV + ": '" + raw + "'", e);
        }
    }

    private static String effortOf(LlmSpec spec, UnaryOperator<String> env) {
        var effort = spec.effort() != null
                ? spec.effort()
                : env.apply(spec.provider().extraEnv().get(LlmClientProperties.EXTRA_EFFORT));
        return effort == null || effort.isBlank() ? null : effort.strip();
    }
}
