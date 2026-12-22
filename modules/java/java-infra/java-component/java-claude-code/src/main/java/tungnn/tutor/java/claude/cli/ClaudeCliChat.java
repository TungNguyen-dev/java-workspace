package tungnn.tutor.java.claude.cli;

import java.util.Objects;
import java.util.function.Consumer;

public final class ClaudeCliChat {
    private ClaudeCliChat() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static ClaudeCliResult ask(String system, String user, ClaudeCliOptions options) {
        return ask(ClaudeCliRequest.of(system, user), options);
    }

    public static ClaudeCliResult ask(ClaudeCliRequest request, ClaudeCliOptions options) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(options, "options must not be null");
        return ClaudeCliProcess.withSystemFile(request.system(), systemFile -> {
            var command = ClaudeCliCommand.chat(options, systemFile.toString(), false)
                    .noPersistence()
                    .effort()
                    .maxTurns()
                    .jsonSchema(request.jsonSchema())
                    .build();
            return ClaudeCliProcess.parse(
                    ClaudeCliProcess.execute(command, request.user(), options.workDir(), options));
        });
    }

    public static ClaudeCliResult stream(ClaudeCliRequest request, ClaudeCliOptions options, Consumer<String> onText) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(options, "options must not be null");
        Objects.requireNonNull(onText, "onText must not be null");
        return ClaudeCliProcess.withSystemFile(request.system(), systemFile -> {
            var command = ClaudeCliCommand.chat(options, systemFile.toString(), true)
                    .noPersistence()
                    .effort()
                    .maxTurns()
                    .jsonSchema(request.jsonSchema())
                    .build();
            return ClaudeCliProcess.streamProcess(command, request.user(), options, onText);
        });
    }
}
