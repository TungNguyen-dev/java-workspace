package tungnn.tutor.java.ai.skill;

public record LlmSkillResult(String text, Double costUsd, long inputTokens, long outputTokens, int permissionDenials) {}
