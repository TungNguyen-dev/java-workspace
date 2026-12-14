package tungnn.tutor.java.claude.cli;

import com.anthropic.core.ObjectMappers;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.claude.support.ClaudeException;

public final class ClaudeCliUtils {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeCliUtils.class);
    private static final int MAX_DETAIL_CHARS = 500;
    private static final String TURN_LIMIT_SUBTYPE = "error_max_turns";
    private static final String SKILL_TOOLS = "Skill,Read,Write,Edit,Glob,Grep,Bash(python3:*)";

    private ClaudeCliUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static ClaudeCliResult ask(String system, String user, ClaudeCliOptions options) {
        return ask(ClaudeCliRequest.of(system, user), options);
    }

    public static ClaudeCliResult ask(ClaudeCliRequest request, ClaudeCliOptions options) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(options, "options must not be null");
        var systemFile = writeSystemPrompt(request.system() == null ? "" : request.system());
        try {
            var command = baseCommand(systemFile.toString(), options, false);
            command.add("--no-session-persistence");
            addEffort(command, options);
            addMaxTurns(command, options);
            addJsonSchema(command, request);
            return parse(execute(command, request.user(), options.workDir(), options));
        } finally {
            delete(systemFile);
        }
    }

    public static ClaudeCliResult stream(ClaudeCliRequest request, ClaudeCliOptions options, Consumer<String> onText) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(options, "options must not be null");
        Objects.requireNonNull(onText, "onText must not be null");
        var systemFile = writeSystemPrompt(request.system() == null ? "" : request.system());
        try {
            var command = baseCommand(systemFile.toString(), options, true);
            command.add("--no-session-persistence");
            addEffort(command, options);
            addMaxTurns(command, options);
            addJsonSchema(command, request);
            return streamProcess(command, request.user(), options, onText);
        } finally {
            delete(systemFile);
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOGGER.debug("Cannot delete {}: {}", file, e.getMessage());
        }
    }

    public static ClaudeCliResult runSkill(
            String skillName, String prompt, String appendSystemPrompt, Path workDir, ClaudeCliOptions options) {
        Objects.requireNonNull(prompt, "prompt must not be null");
        Objects.requireNonNull(workDir, "workDir must not be null");
        Objects.requireNonNull(options, "options must not be null");
        var command = new ArrayList<>(List.of(
                options.executable(),
                "-p",
                "--model",
                options.model(),
                "--strict-mcp-config",
                // only user settings: that is where the skills live, project and local settings stay out
                "--setting-sources",
                "user",
                "--permission-mode",
                "acceptEdits",
                "--allowedTools",
                SKILL_TOOLS,
                "--no-session-persistence",
                "--output-format",
                "json"));
        addEffort(command, options);
        addMaxTurns(command, options);
        var systemFile = appendSystemPrompt == null ? null : writeSystemPrompt(appendSystemPrompt);
        try {
            if (systemFile != null) {
                command.addAll(List.of("--append-system-prompt-file", systemFile.toString()));
            }
            return parse(execute(command, skillPrompt(skillName, prompt), workDir, options));
        } finally {
            if (systemFile != null) {
                delete(systemFile);
            }
        }
    }

    public static final String SKILL_COMMAND_FORMAT = "/%s %s";

    public static String skillName(String raw) {
        var name = raw.strip().replaceFirst("^/", "");
        if (name.isEmpty() || name.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Skill name must be a single token, got '" + raw + "'");
        }
        return name;
    }

    static String skillPrompt(String skillName, String prompt) {
        if (skillName == null || skillName.isBlank()) {
            return prompt;
        }
        return SKILL_COMMAND_FORMAT.formatted(skillName(skillName), prompt);
    }

    static ClaudeCliResult parse(String stdout) {
        JsonNode node;
        try {
            node = ObjectMappers.jsonMapper().readTree(stdout);
        } catch (IOException e) {
            throw new ClaudeException("Claude CLI returned unreadable output: " + abbreviate(stdout), e);
        }
        var text = node.path("result").asText("");
        var subtype = node.path("subtype").asText("");
        var stopReason = node.path("stop_reason").asText(null);
        var usage = node.path("usage");
        var cost =
                node.hasNonNull("total_cost_usd") ? node.get("total_cost_usd").asDouble() : null;
        var structured = node.hasNonNull("structured_output")
                ? node.get("structured_output").toString()
                : null;
        var result = new ClaudeCliResult(
                text,
                stopReason,
                cost,
                usage.path("input_tokens").asLong(0),
                usage.path("output_tokens").asLong(0),
                usage.path("output_tokens_details").path("thinking_tokens").asLong(0),
                usage.path("cache_read_input_tokens").asLong(0),
                usage.path("cache_creation_input_tokens").asLong(0),
                node.path("permission_denials").size(),
                structured);
        if (TURN_LIMIT_SUBTYPE.equals(subtype)) {
            throw new ClaudeCliFailure(
                    "Claude CLI stopped at the turn limit (subtype=%s): %s"
                            .formatted(subtype, node.path("errors").path(0).asText("no details")),
                    result);
        }
        if (node.path("is_error").asBoolean(false) || (!subtype.isEmpty() && !"success".equals(subtype))) {
            throw new ClaudeCliFailure(
                    "Claude CLI failed (subtype=%s, api_status=%s): %s"
                            .formatted(subtype, node.path("api_error_status").asText("none"), abbreviate(text)),
                    result);
        }
        if ("max_tokens".equals(stopReason)) {
            throw new ClaudeCliFailure("Claude response was truncated at max_tokens", result);
        }
        if (text.isBlank() && structured == null) {
            throw new ClaudeCliFailure("Claude CLI returned an empty result", result);
        }
        LOGGER.debug(
                "Claude CLI call done [cost={}, in={}, out={}]", cost, result.inputTokens(), result.outputTokens());
        return result;
    }

    public static ClaudeCliResult converse(
            String system, String user, String sessionId, boolean resume, ClaudeCliOptions options) {
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(options, "options must not be null");
        var systemFile = writeSystemPrompt(system == null ? "" : system);
        try {
            var command = baseCommand(systemFile.toString(), options, false);
            command.addAll(List.of(resume ? "--resume" : "--session-id", sessionId));
            addEffort(command, options);
            addMaxTurns(command, options);
            return parse(execute(command, user, options.workDir(), options));
        } finally {
            delete(systemFile);
        }
    }

    private static List<String> baseCommand(String systemFile, ClaudeCliOptions options, boolean streaming) {
        var command = new ArrayList<>(List.of(
                options.executable(),
                "-p",
                "--model",
                options.model(),
                "--system-prompt-file",
                systemFile,
                "--tools",
                "",
                "--strict-mcp-config",
                "--setting-sources",
                "",
                "--disable-slash-commands",
                "--output-format",
                streaming ? "stream-json" : "json"));
        if (streaming) {
            command.addAll(List.of("--verbose", "--include-partial-messages"));
        }
        return command;
    }

    private static void addJsonSchema(List<String> command, ClaudeCliRequest request) {
        if (request.jsonSchema() != null && !request.jsonSchema().isBlank()) {
            command.addAll(List.of("--json-schema", request.jsonSchema()));
        }
    }

    private static void addEffort(List<String> command, ClaudeCliOptions options) {
        if (options.effort() != null && !options.effort().isBlank()) {
            command.addAll(List.of("--effort", options.effort()));
        }
    }

    private static void addMaxTurns(List<String> command, ClaudeCliOptions options) {
        if (options.maxTurns() != null) {
            command.addAll(List.of("--max-turns", options.maxTurns().toString()));
        }
    }

    private static boolean isTurnLimit(String stdout) {
        try {
            return TURN_LIMIT_SUBTYPE.equals(
                    ObjectMappers.jsonMapper().readTree(stdout).path("subtype").asText(""));
        } catch (IOException e) {
            return false;
        }
    }

    private static Process start(List<String> command, Path workDir, ClaudeCliOptions options) {
        try {
            return new ProcessBuilder(command).directory(workDir.toFile()).start();
        } catch (IOException e) {
            throw new ClaudeException(
                    "Cannot start the Claude CLI '%s' (set %s): %s"
                            .formatted(options.executable(), ClaudeCliOptions.PATH_ENV, e.getMessage()),
                    e);
        }
    }

    private static Thread writeStdinAsync(Process process, String stdinText) {
        // a CLI that stops reading would block a synchronous write once the pipe is full, before any timeout applies
        return Thread.ofVirtual().start(() -> writeStdin(process, stdinText));
    }

    private static void writeStdin(Process process, String stdinText) {
        try (var stdin = process.getOutputStream()) {
            stdin.write(stdinText.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // the process may have exited early; its exit code and stderr explain why
            LOGGER.debug("Cannot write the prompt to the Claude CLI: {}", e.getMessage());
        }
    }

    private static String execute(List<String> command, String stdinText, Path workDir, ClaudeCliOptions options) {
        var process = start(command, workDir, options);
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var outReader = pump(process.getInputStream(), stdout);
        var errReader = pump(process.getErrorStream(), stderr);
        try {
            writeStdinAsync(process, stdinText);
            if (!process.waitFor(options.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new ClaudeException("Claude CLI timed out after " + options.timeout());
            }
            outReader.join();
            errReader.join();
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new ClaudeException("Interrupted while waiting for the Claude CLI", e);
        }
        var out = stdout.toString(StandardCharsets.UTF_8);
        // a turn-limit stop exits non-zero but still reports its cost, so parse() raises it with the usage
        if (process.exitValue() != 0 && !isTurnLimit(out)) {
            throw new ClaudeException(
                    failureMessage(process.exitValue(), out, stderr.toString(StandardCharsets.UTF_8)));
        }
        return out;
    }

    private static ClaudeCliResult streamProcess(
            List<String> command, String stdinText, ClaudeCliOptions options, Consumer<String> onText) {
        var process = start(command, options.workDir(), options);
        var stderr = new ByteArrayOutputStream();
        var errReader = pump(process.getErrorStream(), stderr);
        var reader = Thread.currentThread();
        var timedOut = new AtomicBoolean();
        var watchdog = Thread.ofVirtual().start(() -> {
            var deadline = System.nanoTime() + options.timeout().toNanos();
            try {
                // a blocked read cannot be interrupted, so the watchdog kills the process when the reader is
                // interrupted (the caller cancelled) or the deadline passes
                while (!process.waitFor(100, TimeUnit.MILLISECONDS)) {
                    if (reader.isInterrupted() || System.nanoTime() > deadline) {
                        timedOut.set(!reader.isInterrupted());
                        process.destroyForcibly();
                        return;
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        String resultLine = null;
        try {
            writeStdinAsync(process, stdinText);
            try (var lines =
                    new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = lines.readLine()) != null) {
                    var text = textDelta(line);
                    if (text != null) {
                        onText.accept(text);
                    } else if (isResult(line)) {
                        resultLine = line;
                    }
                }
            } catch (IOException e) {
                LOGGER.debug("Cannot read the Claude CLI output: {}", e.getMessage());
            }
            process.waitFor();
            errReader.join();
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new ClaudeException("Interrupted while waiting for the Claude CLI", e);
        } finally {
            watchdog.interrupt();
        }
        if (reader.isInterrupted()) {
            throw new ClaudeException("The Claude CLI stream was cancelled");
        }
        if (timedOut.get()) {
            throw new ClaudeException("Claude CLI timed out after " + options.timeout());
        }
        var err = stderr.toString(StandardCharsets.UTF_8);
        if (process.exitValue() != 0 && !(resultLine != null && isTurnLimit(resultLine))) {
            throw new ClaudeException(failureMessage(process.exitValue(), resultLine == null ? "" : resultLine, err));
        }
        if (resultLine == null) {
            throw new ClaudeException("Claude CLI stream ended without a result: " + abbreviate(err));
        }
        return parse(resultLine);
    }

    static String textDelta(String line) {
        if (!line.contains("text_delta")) {
            return null;
        }
        try {
            var node = ObjectMappers.jsonMapper().readTree(line);
            var delta = node.path("event").path("delta");
            if ("stream_event".equals(node.path("type").asText())
                    && "text_delta".equals(delta.path("type").asText())) {
                return delta.path("text").asText("");
            }
        } catch (IOException e) {
            LOGGER.debug("Skipping an unreadable Claude CLI stream line: {}", e.getMessage());
        }
        return null;
    }

    private static boolean isResult(String line) {
        // the final line is the same document as the plain json output; quotes inside message text are escaped
        return !line.startsWith("{\"type\":\"stream_event\"") && line.contains("\"type\":\"result\"");
    }

    private static String failureMessage(int exitCode, String stdout, String stderr) {
        try {
            var node = ObjectMappers.jsonMapper().readTree(stdout);
            var result = node.path("result").asText("");
            if (node.isObject() && !result.isBlank()) {
                return "Claude CLI exited with code %d (subtype=%s, api_status=%s): %s"
                        .formatted(
                                exitCode,
                                node.path("subtype").asText(""),
                                node.path("api_error_status").asText("none"),
                                abbreviate(result));
            }
        } catch (IOException e) {
            LOGGER.debug("The Claude CLI error output is not JSON: {}", e.getMessage());
        }
        return "Claude CLI exited with code %d: %s".formatted(exitCode, abbreviate(stdout.isBlank() ? stderr : stdout));
    }

    private static Thread pump(java.io.InputStream in, ByteArrayOutputStream sink) {
        var thread = Thread.ofVirtual().unstarted(() -> {
            try (in) {
                in.transferTo(sink);
            } catch (IOException e) {
                LOGGER.debug("Cannot read the Claude CLI output: {}", e.getMessage());
            }
        });
        thread.start();
        return thread;
    }

    private static Path writeSystemPrompt(String system) {
        try {
            var file = Files.createTempFile("claude-system-", ".md");
            Files.writeString(file, system, StandardCharsets.UTF_8);
            return file;
        } catch (IOException e) {
            throw new ClaudeException("Cannot write the system prompt file: " + e.getMessage(), e);
        }
    }

    private static String abbreviate(String text) {
        var value = text == null ? "" : text.strip();
        return value.length() <= MAX_DETAIL_CHARS ? value : value.substring(0, MAX_DETAIL_CHARS) + "...";
    }
}
