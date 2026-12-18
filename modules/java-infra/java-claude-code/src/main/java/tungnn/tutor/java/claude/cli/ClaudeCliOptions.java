package tungnn.tutor.java.claude.cli;

import com.anthropic.models.messages.Model;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.claude.ClaudeException;

public record ClaudeCliOptions(
        String executable, String model, String effort, Duration timeout, Path workDir, Integer maxTurns) {
    public static final String PATH_ENV = "CLAUDE_CLI_PATH";
    public static final String EFFORT_ENV = "CLAUDE_CLI_EFFORT";
    public static final String TIMEOUT_SECONDS_ENV = "CLAUDE_CLI_TIMEOUT_SECONDS";
    public static final String MAX_TURNS_ENV = "CLAUDE_CLI_MAX_TURNS";

    private static final String DEFAULT_EXECUTABLE = "claude";
    private static final String DEFAULT_EFFORT = "medium";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10);

    public ClaudeCliOptions {
        Objects.requireNonNull(executable, "executable must not be null");
        Objects.requireNonNull(model, "model must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        if (maxTurns != null && maxTurns < 1) {
            throw new IllegalArgumentException("maxTurns must be positive");
        }
        if (workDir == null) {
            workDir = emptyWorkDir();
        }
    }

    public ClaudeCliOptions(String executable, String model, String effort, Duration timeout, Path workDir) {
        this(executable, model, effort, timeout, workDir, null);
    }

    public static ClaudeCliOptions defaults(String model) {
        return new ClaudeCliOptions(DEFAULT_EXECUTABLE, model, DEFAULT_EFFORT, DEFAULT_TIMEOUT, null);
    }

    public static ClaudeCliOptions forModel(Model model) {
        return defaults(model.asString());
    }

    public static ClaudeCliOptions fromEnv(String model) {
        return fromEnv(System.getenv(), model);
    }

    public static ClaudeCliOptions fromEnv(Map<String, String> env, String model) {
        return fromEnv(env::get, model);
    }

    public static ClaudeCliOptions fromEnv(UnaryOperator<String> env, String model) {
        return new ClaudeCliOptions(
                value(env, PATH_ENV, DEFAULT_EXECUTABLE),
                model,
                value(env, EFFORT_ENV, DEFAULT_EFFORT),
                Duration.ofSeconds(seconds(env)),
                null,
                parseMaxTurns(MAX_TURNS_ENV, env.apply(MAX_TURNS_ENV)));
    }

    public ClaudeCliOptions withModel(String newModel) {
        if (newModel == null || newModel.isBlank()) {
            return this;
        }
        return new ClaudeCliOptions(executable, newModel.strip(), effort, timeout, workDir, maxTurns);
    }

    public ClaudeCliOptions withEffort(String newEffort) {
        if (newEffort == null || newEffort.isBlank()) {
            return this;
        }
        return new ClaudeCliOptions(executable, model, newEffort.strip(), timeout, workDir, maxTurns);
    }

    public ClaudeCliOptions withTimeout(Duration newTimeout) {
        return new ClaudeCliOptions(executable, model, effort, newTimeout, workDir, maxTurns);
    }

    public ClaudeCliOptions withMaxTurns(Integer newMaxTurns) {
        return new ClaudeCliOptions(executable, model, effort, timeout, workDir, newMaxTurns);
    }

    public static Integer parseMaxTurns(String name, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            var turns = Integer.parseInt(raw.strip());
            if (turns > 0) {
                return turns;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid value for " + name + ": '" + raw + "'", e);
        }
        throw new IllegalArgumentException("Invalid value for " + name + ": '" + raw + "'");
    }

    private static String value(UnaryOperator<String> env, String name, String defaultValue) {
        var raw = env.apply(name);
        return raw == null || raw.isBlank() ? defaultValue : raw.strip();
    }

    private static long seconds(UnaryOperator<String> env) {
        var raw = env.apply(TIMEOUT_SECONDS_ENV);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_TIMEOUT.toSeconds();
        }
        try {
            return Long.parseLong(raw.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid value for " + TIMEOUT_SECONDS_ENV + ": '" + raw + "'", e);
        }
    }

    // An empty directory keeps project CLAUDE.md files and local settings out of the call
    private static Path emptyWorkDir() {
        try {
            var dir = Files.createTempDirectory("claude-cli-");
            dir.toFile().deleteOnExit();
            return dir;
        } catch (java.io.IOException e) {
            throw new ClaudeException("Cannot create a working directory for the Claude CLI: " + e.getMessage(), e);
        }
    }
}
