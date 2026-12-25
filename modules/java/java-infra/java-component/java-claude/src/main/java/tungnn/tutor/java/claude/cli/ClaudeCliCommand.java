package tungnn.tutor.java.claude.cli;

import java.util.ArrayList;
import java.util.List;

final class ClaudeCliCommand {
    private final List<String> args;
    private final ClaudeCliOptions options;

    private ClaudeCliCommand(ClaudeCliOptions options, List<String> args) {
        this.options = options;
        this.args = new ArrayList<>(args);
    }

    static ClaudeCliCommand chat(ClaudeCliOptions options, String systemFile, boolean streaming) {
        var command = new ClaudeCliCommand(
                options,
                List.of(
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
            command.args.addAll(List.of("--verbose", "--include-partial-messages"));
        }
        return command;
    }

    static ClaudeCliCommand skill(ClaudeCliOptions options, String allowedTools) {
        return new ClaudeCliCommand(
                options,
                List.of(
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
                        allowedTools,
                        "--no-session-persistence",
                        "--output-format",
                        "json"));
    }

    ClaudeCliCommand noPersistence() {
        args.add("--no-session-persistence");
        return this;
    }

    ClaudeCliCommand session(String sessionId, boolean resume) {
        args.addAll(List.of(resume ? "--resume" : "--session-id", sessionId));
        return this;
    }

    ClaudeCliCommand effort() {
        if (options.effort() != null && !options.effort().isBlank()) {
            args.addAll(List.of("--effort", options.effort()));
        }
        return this;
    }

    ClaudeCliCommand maxTurns() {
        if (options.maxTurns() != null) {
            args.addAll(List.of("--max-turns", options.maxTurns().toString()));
        }
        return this;
    }

    ClaudeCliCommand jsonSchema(String jsonSchema) {
        if (jsonSchema != null && !jsonSchema.isBlank()) {
            args.addAll(List.of("--json-schema", jsonSchema));
        }
        return this;
    }

    ClaudeCliCommand appendSystemPromptFile(String file) {
        args.addAll(List.of("--append-system-prompt-file", file));
        return this;
    }

    List<String> build() {
        return List.copyOf(args);
    }
}
