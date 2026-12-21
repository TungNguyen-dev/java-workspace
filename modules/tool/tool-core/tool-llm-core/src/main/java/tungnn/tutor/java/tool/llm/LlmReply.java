package tungnn.tutor.java.tool.llm;

public record LlmReply(String text, Long inputTokens, Long outputTokens, Double costUsd) {

    public boolean hasTokens() {
        return inputTokens != null || outputTokens != null;
    }
}
