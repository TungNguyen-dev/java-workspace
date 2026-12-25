package tungnn.tutor.java.claude.cli;

public class ClaudeCliException extends RuntimeException {
    public ClaudeCliException(String message) {
        super(message);
    }

    public ClaudeCliException(String message, Throwable cause) {
        super(message, cause);
    }
}
