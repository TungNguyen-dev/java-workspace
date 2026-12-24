package tungnn.tutor.java.tool.doctrans.tcm.core;

import tungnn.tutor.java.ai.provider.LlmProvider;

public enum TranslationEngine {
    LLM("llm"),
    CLAUDE_SKILL(LlmProvider.CLAUDE_SKILL.cliName()),
    CLAUDE_SESSION(LlmProvider.CLAUDE_SESSION.cliName());

    private final String cliName;

    TranslationEngine(String cliName) {
        this.cliName = cliName;
    }

    public static TranslationEngine of(LlmProvider provider) {
        return switch (provider) {
            case CLAUDE_SKILL -> CLAUDE_SKILL;
            case CLAUDE_SESSION -> CLAUDE_SESSION;
            default -> LLM;
        };
    }

    public String cliName() {
        return cliName;
    }
}
