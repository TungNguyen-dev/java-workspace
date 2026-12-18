package tungnn.tutor.java.claude.cli;

public record ClaudeCliResult(
        String text,
        String stopReason,
        Double costUsd,
        long inputTokens,
        long outputTokens,
        long thinkingTokens,
        long cacheReadTokens,
        long cacheCreationTokens,
        int permissionDenials,
        String structuredOutput) {

    public static ClaudeCliResult of(String text) {
        return new ClaudeCliResult(text, null, null, 0, 0, 0, 0, 0, 0, null);
    }
}
