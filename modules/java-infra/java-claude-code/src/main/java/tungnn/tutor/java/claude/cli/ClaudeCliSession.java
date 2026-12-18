package tungnn.tutor.java.claude.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ClaudeCliSession implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeCliSession.class);

    private final ClaudeCliOptions options;
    private final String system;
    private final List<String> usedIds = new ArrayList<>();
    private String sessionId;
    private boolean started;

    public ClaudeCliSession(ClaudeCliOptions options, String system) {
        this.options = Objects.requireNonNull(options, "options must not be null");
        this.system = system;
        this.sessionId = newId();
    }

    public synchronized ClaudeCliResult send(String user) {
        try {
            var result = turn(system, user, sessionId, started, options);
            started = true;
            return result;
        } catch (RuntimeException e) {
            // the CLI may have created the session before failing, so a retry must not reuse the same id
            if (!started) {
                restart();
            }
            throw e;
        }
    }

    public static ClaudeCliResult turn(
            String system, String user, String sessionId, boolean resume, ClaudeCliOptions options) {
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(options, "options must not be null");
        return ClaudeCliProcess.withSystemFile(system, systemFile -> {
            var command = ClaudeCliCommand.chat(options, systemFile.toString(), false)
                    .session(sessionId, resume)
                    .effort()
                    .maxTurns()
                    .build();
            return ClaudeCliProcess.parse(ClaudeCliProcess.execute(command, user, options.workDir(), options));
        });
    }

    public synchronized void restart() {
        sessionId = newId();
        started = false;
    }

    public synchronized String sessionId() {
        return sessionId;
    }

    @Override
    public synchronized void close() {
        var home = System.getProperty("user.home");
        if (home == null) {
            return;
        }
        var projects = Path.of(home, ".claude", "projects");
        if (!Files.isDirectory(projects)) {
            return;
        }
        try (var dirs = Files.newDirectoryStream(projects, Files::isDirectory)) {
            for (var dir : dirs) {
                for (var id : usedIds) {
                    Files.deleteIfExists(dir.resolve(id + ".jsonl"));
                }
            }
        } catch (IOException e) {
            LOGGER.debug("Cannot delete the Claude CLI session files: {}", e.getMessage());
        }
    }

    private String newId() {
        var id = UUID.randomUUID().toString();
        usedIds.add(id);
        return id;
    }
}
