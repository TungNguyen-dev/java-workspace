package tungnn.tutor.java.ai.chat.session;

import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.model.ChatReply;
import tungnn.tutor.java.ai.chat.MeteredChat;
import tungnn.tutor.java.ai.chat.model.MeteredChatException;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.claude.ClaudeException;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSession;

public final class ClaudeCliSessionChat implements TextChat, MeteredChat, AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeCliSessionChat.class);

    private final ClaudeCliOptions options;
    private ClaudeCliSession session;
    private String system;
    private double lastCost;

    public ClaudeCliSessionChat(ClaudeCliOptions options) {
        this.options = Objects.requireNonNull(options, "options must not be null");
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
        return ChatReply.ofClaudeCli(result, cost);
    }
}
