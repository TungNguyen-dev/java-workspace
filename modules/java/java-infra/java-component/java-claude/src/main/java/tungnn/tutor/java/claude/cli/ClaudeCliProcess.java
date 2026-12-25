package tungnn.tutor.java.claude.cli;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ClaudeCliProcess {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeCliProcess.class);
    private static final int MAX_DETAIL_CHARS = 500;
    private static final String TURN_LIMIT_SUBTYPE = "error_max_turns";
    private static final List<String> REMOVED_ENV =
            List.of("ANTHROPIC_API_KEY", "ANTHROPIC_AUTH_TOKEN", "ANTHROPIC_BASE_URL");
    // only the first JSON value counts, anything the CLI prints after it is ignored
    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private ClaudeCliProcess() {
        throw new UnsupportedOperationException("Utility class");
    }

    static <T> T withSystemFile(String system, Function<Path, T> action) {
        LOGGER.debug("Claude CLI system prompt:\n{}", system);
        var file = writeSystemPrompt(system == null ? "" : system);
        try {
            return action.apply(file);
        } finally {
            delete(file);
        }
    }

    private static void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOGGER.debug("Cannot delete {}: {}", file, e.getMessage());
        }
    }

    static ClaudeCliResult parse(String stdout) {
        JsonNode node;
        try {
            node = JSON.readTree(stdout);
        } catch (JacksonException e) {
            throw new ClaudeCliException("Claude CLI returned unreadable output: " + abbreviate(stdout), e);
        }
        var text = node.path("result").asString("");
        var subtype = node.path("subtype").asString("");
        var stopReason = node.path("stop_reason").asString(null);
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
                            .formatted(subtype, node.path("errors").path(0).asString("no details")),
                    result);
        }
        if (node.path("is_error").asBoolean(false) || (!subtype.isEmpty() && !"success".equals(subtype))) {
            throw new ClaudeCliFailure(
                    "Claude CLI failed (subtype=%s, api_status=%s): %s"
                            .formatted(subtype, node.path("api_error_status").asString("none"), abbreviate(text)),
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

    private static boolean isTurnLimit(String stdout) {
        try {
            return TURN_LIMIT_SUBTYPE.equals(
                    JSON.readTree(stdout).path("subtype").asString(""));
        } catch (JacksonException e) {
            return false;
        }
    }

    private static void logRequest(List<String> command, String stdinText) {
        LOGGER.debug("Claude CLI command: {}", command);
        LOGGER.debug("Claude CLI prompt:\n{}", stdinText);
    }

    private static Process start(List<String> command, Path workDir, ClaudeCliOptions options) {
        try {
            var builder = new ProcessBuilder(command).directory(workDir.toFile());
            // these are meant for the API calls of this process, claude would use them instead of its login and
            // endpoint
            builder.environment().keySet().removeAll(REMOVED_ENV);
            return builder.start();
        } catch (IOException e) {
            throw new ClaudeCliException(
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

    static String execute(List<String> command, String stdinText, Path workDir, ClaudeCliOptions options) {
        logRequest(command, stdinText);
        var process = start(command, workDir, options);
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        var outReader = pump(process.getInputStream(), stdout);
        var errReader = pump(process.getErrorStream(), stderr);
        try {
            writeStdinAsync(process, stdinText);
            if (!process.waitFor(options.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new ClaudeCliException("Claude CLI timed out after " + options.timeout());
            }
            outReader.join();
            errReader.join();
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new ClaudeCliException("Interrupted while waiting for the Claude CLI", e);
        }
        var out = stdout.toString(StandardCharsets.UTF_8);
        // a turn-limit stop exits non-zero but still reports its cost, so parse() raises it with the usage
        if (process.exitValue() != 0 && !isTurnLimit(out)) {
            throw new ClaudeCliException(
                    failureMessage(process.exitValue(), out, stderr.toString(StandardCharsets.UTF_8)));
        }
        return out;
    }

    static ClaudeCliResult streamProcess(
            List<String> command, String stdinText, ClaudeCliOptions options, Consumer<String> onText) {
        logRequest(command, stdinText);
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
            throw new ClaudeCliException("Interrupted while waiting for the Claude CLI", e);
        } finally {
            watchdog.interrupt();
        }
        if (reader.isInterrupted()) {
            throw new ClaudeCliException("The Claude CLI stream was cancelled");
        }
        if (timedOut.get()) {
            throw new ClaudeCliException("Claude CLI timed out after " + options.timeout());
        }
        var err = stderr.toString(StandardCharsets.UTF_8);
        if (process.exitValue() != 0 && !(resultLine != null && isTurnLimit(resultLine))) {
            throw new ClaudeCliException(
                    failureMessage(process.exitValue(), resultLine == null ? "" : resultLine, err));
        }
        if (resultLine == null) {
            throw new ClaudeCliException("Claude CLI stream ended without a result: " + abbreviate(err));
        }
        return parse(resultLine);
    }

    static String textDelta(String line) {
        if (!line.contains("text_delta")) {
            return null;
        }
        try {
            var node = JSON.readTree(line);
            var delta = node.path("event").path("delta");
            if ("stream_event".equals(node.path("type").asString(""))
                    && "text_delta".equals(delta.path("type").asString(""))) {
                return delta.path("text").asString("");
            }
        } catch (JacksonException e) {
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
            var node = JSON.readTree(stdout);
            var result = node.path("result").asString("");
            if (node.isObject() && !result.isBlank()) {
                return "Claude CLI exited with code %d (subtype=%s, api_status=%s): %s"
                        .formatted(
                                exitCode,
                                node.path("subtype").asString(""),
                                node.path("api_error_status").asString("none"),
                                abbreviate(result));
            }
        } catch (JacksonException e) {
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
            throw new ClaudeCliException("Cannot write the system prompt file: " + e.getMessage(), e);
        }
    }

    private static String abbreviate(String text) {
        var value = text == null ? "" : text.strip();
        return value.length() <= MAX_DETAIL_CHARS ? value : value.substring(0, MAX_DETAIL_CHARS) + "...";
    }
}
