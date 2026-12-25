package tungnn.tutor.java.claude.cli;

public class ClaudeCliFailure extends ClaudeCliException {

    private final transient ClaudeCliResult partialResult;

    public ClaudeCliFailure(String message, ClaudeCliResult partialResult) {
        super(message);
        this.partialResult = partialResult;
    }

    public ClaudeCliResult partialResult() {
        return partialResult;
    }
}
