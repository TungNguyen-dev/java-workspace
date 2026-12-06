package tungnn.tutor.java.tool.meddoc.llm;

import java.util.Objects;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.ChatReply;
import tungnn.tutor.java.ai.chat.MeteredChat;
import tungnn.tutor.java.ai.chat.MeteredChatException;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSession;
import tungnn.tutor.java.claude.support.ClaudeException;

public final class ClaudeSessionChat implements TextChat, MeteredChat, AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeSessionChat.class);

    public static final String MODEL_ENV = "MEDDOC_CLAUDE_SESSION_MODEL";
    public static final String EFFORT_ENV = "MEDDOC_CLAUDE_SESSION_EFFORT";

    private final ClaudeCliOptions options;
    private ClaudeCliSession session;
    private String system;
    private double lastCost;

    public ClaudeSessionChat(ClaudeCliOptions options) {
        this.options = Objects.requireNonNull(options, "options must not be null");
    }

    public static ClaudeCliOptions optionsFromEnv(UnaryOperator<String> env, String model, String effort) {
        var options = ClaudeCliOptions.fromEnv(env);
        var chosenModel = model != null && !model.isBlank() ? model : env.apply(MODEL_ENV);
        var chosenEffort = effort != null && !effort.isBlank() ? effort : env.apply(EFFORT_ENV);
        return options.withModel(chosenModel).withEffort(chosenEffort);
    }

    public ClaudeCliOptions options() {
        return options;
    }

    @Override
    public String chat(String system, String user) {
        return chatWithUsage(system, user).text();
    }

    @Override
    public synchronized ChatReply chatWithUsage(String system, String user) {
        Objects.requireNonNull(user, "user message must not be null");
        var current = system == null ? "" : system;
        // the system prompt is recorded on the first turn of a session, so a different one needs a new session
        if (session == null || !current.equals(this.system)) {
            closeSession();
            session = new ClaudeCliSession(options, current);
            lastCost = 0;
            this.system = current;
        }
        try {
            return replyOf(session.send(user));
        } catch (ClaudeCliFailure e) {
            var reply = replyOf(e.partialResult());
            restartAfterFailure(e);
            throw new MeteredChatException(e, reply);
        } catch (ClaudeException e) {
            restartAfterFailure(e);
            throw e;
        }
    }

    @Override
    public synchronized void close() {
        closeSession();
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

    private ChatReply replyOf(ClaudeCliResult result) {
        if (result == null) {
            return ChatReply.withoutUsage(null);
        }
        // the CLI reports the cost of the whole session so far, so one turn costs the difference
        Double cost = null;
        if (result.costUsd() != null) {
            cost = Math.max(0, result.costUsd() - lastCost);
            lastCost = result.costUsd();
        }
        return new ChatReply(
                result.text(),
                result.inputTokens() + result.cacheReadTokens() + result.cacheCreationTokens(),
                result.cacheReadTokens(),
                result.outputTokens(),
                result.thinkingTokens(),
                cost);
    }
}
