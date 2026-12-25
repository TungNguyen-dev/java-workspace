package tungnn.tutor.java.ai.model.factory;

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
        var effort = properties.effort() == null ? null : properties.effort().key();
        var timeout = ClaudeCliOptions.parseTimeout(
                "Invalid claude-cli timeout seconds",
                properties.extra(ProviderExtraKeys.TIMEOUT_SECONDS),
                defaults.timeout());
        var options = defaults.withExecutable(properties.extra(ProviderExtraKeys.EXECUTABLE))
                .withEffort(effort)
                .withTimeout(timeout)
                .withMaxTurns(ClaudeCliOptions.parseMaxTurns(
                        ClaudeCliOptions.MAX_TURNS_ENV, properties.extra(ProviderExtraKeys.MAX_TURNS)));
        var maxToolRounds = ClaudeCliOptions.parseMaxTurns(
                MAX_TOOL_ROUNDS_ENV, properties.extra(ProviderExtraKeys.MAX_TOOL_ROUNDS));
        return new ClaudeCliChatModel(options, maxToolRounds);
    }
}
