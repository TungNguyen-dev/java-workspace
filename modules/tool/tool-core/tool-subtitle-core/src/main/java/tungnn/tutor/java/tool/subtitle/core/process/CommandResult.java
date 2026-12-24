package tungnn.tutor.java.tool.subtitle.core.process;

public record CommandResult(int exitCode, String stdout, String stderr) {

    private static final int TAIL_LENGTH = 2000;

    public String stderrTail() {
        var text = stderr.strip();
        return text.length() <= TAIL_LENGTH ? text : text.substring(text.length() - TAIL_LENGTH);
    }
}
