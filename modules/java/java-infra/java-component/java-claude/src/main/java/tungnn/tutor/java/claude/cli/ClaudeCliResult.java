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

    public static ClaudeCliResult sum(ClaudeCliResult latest, ClaudeCliResult earlier) {
        if (latest == null || earlier == null) {
            return latest == null ? earlier : latest;
        }
        var cost = latest.costUsd() == null ? earlier.costUsd() : latest.costUsd();
        if (latest.costUsd() != null && earlier.costUsd() != null) {
            cost = Double.valueOf(latest.costUsd() + earlier.costUsd());
        }
        return new ClaudeCliResult(
                latest.text(),
                latest.stopReason(),
                cost,
                latest.inputTokens() + earlier.inputTokens(),
                latest.outputTokens() + earlier.outputTokens(),
                latest.thinkingTokens() + earlier.thinkingTokens(),
                latest.cacheReadTokens() + earlier.cacheReadTokens(),
                latest.cacheCreationTokens() + earlier.cacheCreationTokens(),
                latest.permissionDenials(),
                latest.structuredOutput());
    }
}
