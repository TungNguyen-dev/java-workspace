package tungnn.tutor.java.ai.model;

import java.util.Objects;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.claude.cli.ClaudeCliException;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSession;

public final class ClaudeCliSessionChatModel implements ChatModel, AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeCliSessionChatModel.class);

    private final ClaudeCliOptions options;
    private ClaudeCliSession session;
    private String system;
    private double lastCost;

    public ClaudeCliSessionChatModel(ClaudeCliOptions options) {
        this.options = Objects.requireNonNull(options, "options must not be null");
    }

    public static ClaudeCliSessionChatModel create(LlmSettings settings, UnaryOperator<String> env) {
        if (settings == null) {
            throw new IllegalArgumentException("A Claude CLI session needs a model");
        }
        if (settings.provider() != LlmProvider.CLAUDE_CLI) {
            throw new IllegalArgumentException(settings.provider().cliName()
                    + " cannot run a session, expected "
                    + LlmProvider.CLAUDE_CLI.cliName());
        }
        return new ClaudeCliSessionChatModel(ClaudeCliOptions.fromEnv(env, settings.modelId())
                .withEffort(settings.effort() == null ? null : settings.effort().key()));
    }

    public ClaudeCliOptions options() {
        return options;
    }

    public String model() {
        return options.model();
    }

    public String effort() {
        return options.effort();
    }

    @Override
    public ChatOptions getOptions() {
        return ClaudeCliChatOptions.builder()
                .model(options.model())
                .effort(options.effort())
                .timeout(options.timeout())
                .build();
    }

    @Override
    public synchronized ChatResponse call(Prompt prompt) {
        var user = userOf(prompt);
        Objects.requireNonNull(user, "user message must not be null");
        var current = systemOf(prompt);
        // the system prompt is recorded on the first turn of a session, so a different one needs a new session
        if (session == null || !current.equals(this.system)) {
            closeSession();
            session = new ClaudeCliSession(options, current);
            lastCost = 0;
            this.system = current;
        }
        try {
            return ClaudeCliChatModel.toResponse(turnOf(session.send(user)), null, false, true);
        } catch (ClaudeCliFailure e) {
            var partial = e.partialResult() == null ? null : turnOf(e.partialResult());
            restartAfterFailure(e);
            throw new ChatModelFailure(
                    e, partial == null ? null : ClaudeCliChatModel.toResponse(partial, null, false, false));
        } catch (ClaudeCliException e) {
            restartAfterFailure(e);
            throw e;
        }
    }

    @Override
    public synchronized void close() {
        closeSession();
    }

    private static String systemOf(Prompt prompt) {
        return prompt.getInstructions().stream()
                .filter(SystemMessage.class::isInstance)
                .map(message -> message.getText())
                .filter(text -> text != null && !text.isBlank())
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse("");
    }

    private static String userOf(Prompt prompt) {
        return prompt.getInstructions().stream()
                .filter(UserMessage.class::isInstance)
                .map(message -> message.getText())
                .reduce((left, right) -> right)
                .orElse(null);
    }

    private void restartAfterFailure(RuntimeException cause) {
        // a failed turn may leave the session in an unknown state, so the next section starts a fresh one
        LOGGER.warn("The Claude session turn failed, the next section starts a new session: {}", cause.getMessage());
        session.restart();
        lastCost = 0;
    }

    private void closeSession() {
        if (session != null) {
            session.close();
            session = null;
        }
    }

    private ClaudeCliResult turnOf(ClaudeCliResult result) {
        // the CLI reports the cost of the whole session so far, so one turn costs the difference
        if (result.costUsd() == null) {
            return result;
        }
        var cost = Math.max(0, result.costUsd() - lastCost);
        lastCost = result.costUsd();
        return new ClaudeCliResult(
                result.text(),
                result.stopReason(),
                cost,
                result.inputTokens(),
                result.outputTokens(),
                result.thinkingTokens(),
                result.cacheReadTokens(),
                result.cacheCreationTokens(),
                result.permissionDenials(),
                result.structuredOutput());
    }
}
