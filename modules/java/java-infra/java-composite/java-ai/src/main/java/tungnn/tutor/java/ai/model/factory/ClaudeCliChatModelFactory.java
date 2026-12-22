package tungnn.tutor.java.ai.model.factory;

import java.time.Duration;
import org.springframework.ai.chat.model.ChatModel;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.model.ClaudeCliChatModel;
import tungnn.tutor.java.ai.provider.ProviderExtraKeys;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;

public final class ClaudeCliChatModelFactory implements ChatModelFactory {

    public static final String MAX_TOOL_ROUNDS_ENV = "CLAUDE_CLI_MAX_TOOL_ROUNDS";

    @Override
    public ChatModel create(LlmClientProperties properties) {
        var defaults = ClaudeCliOptions.defaults(properties.model());
        var executable = orDefault(properties.extra(ProviderExtraKeys.EXECUTABLE), defaults.executable());
        var effort = properties.effort() == null
                ? defaults.effort()
                : properties.effort().key();
        var options = new ClaudeCliOptions(executable, properties.model(), effort, timeout(properties, defaults), null)
                .withMaxTurns(ClaudeCliOptions.parseMaxTurns(
                        ClaudeCliOptions.MAX_TURNS_ENV, properties.extra(ProviderExtraKeys.MAX_TURNS)));
        var maxToolRounds = ClaudeCliOptions.parseMaxTurns(
                MAX_TOOL_ROUNDS_ENV, properties.extra(ProviderExtraKeys.MAX_TOOL_ROUNDS));
        return new ClaudeCliChatModel(options, maxToolRounds);
    }

    private static Duration timeout(LlmClientProperties properties, ClaudeCliOptions defaults) {
        var raw = properties.extra(ProviderExtraKeys.TIMEOUT_SECONDS);
        if (raw == null) {
            return defaults.timeout();
        }
        try {
            return Duration.ofSeconds(Long.parseLong(raw));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid claude-cli timeout seconds: '" + raw + "'", e);
        }
    }

    private static String orDefault(String value, String fallback) {
        return value == null ? fallback : value;
    }
}
