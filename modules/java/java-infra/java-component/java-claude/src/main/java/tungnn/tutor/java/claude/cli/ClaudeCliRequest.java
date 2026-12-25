package tungnn.tutor.java.claude.cli;

import java.util.Objects;

public record ClaudeCliRequest(String system, String user, String jsonSchema) {
    public ClaudeCliRequest {
        Objects.requireNonNull(user, "user must not be null");
    }

    public static ClaudeCliRequest of(String system, String user) {
        return new ClaudeCliRequest(system, user, null);
    }
}
