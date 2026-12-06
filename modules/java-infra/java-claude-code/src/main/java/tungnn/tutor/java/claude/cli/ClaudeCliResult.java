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

    public ClaudeCliResult(
            String text,
            String stopReason,
            Double costUsd,
            long inputTokens,
            long outputTokens,
            long thinkingTokens,
            long cacheReadTokens,
            long cacheCreationTokens) {
        this(
                text,
                stopReason,
                costUsd,
                inputTokens,
                outputTokens,
                thinkingTokens,
                cacheReadTokens,
                cacheCreationTokens,
                0,
                null);
    }

    public ClaudeCliResult(
            String text,
            String stopReason,
            Double costUsd,
            long inputTokens,
            long outputTokens,
            long thinkingTokens,
            long cacheReadTokens,
            long cacheCreationTokens,
            int permissionDenials) {
        this(
                text,
                stopReason,
                costUsd,
                inputTokens,
                outputTokens,
                thinkingTokens,
                cacheReadTokens,
                cacheCreationTokens,
                permissionDenials,
                null);
    }
}
