package tungnn.tutor.java.tool.doctrans.tcm.core;

import tungnn.tutor.java.ai.config.LlmChoice;
import tungnn.tutor.java.ai.config.LlmModel;
import tungnn.tutor.java.ai.config.LlmSpec;

public enum TranslationEngine {
    LLM("llm"),
    CLAUDE_SKILL(LlmModel.SKILL_ENGINE),
    CLAUDE_SESSION(LlmModel.SESSION_ENGINE);

    private final String cliName;

    TranslationEngine(String cliName) {
        this.cliName = cliName;
    }

    public static TranslationEngine ofSpec(String spec) {
        var engine = LlmChoice.parse(spec).engine();
        for (var candidate : values()) {
            if (candidate != LLM && candidate.cliName.equals(engine)) {
                return candidate;
            }
        }
        return LLM;
    }

    public static boolean isEngineSpec(String spec) {
        return ofSpec(spec) != LLM;
    }

    public static LlmSpec claudeSpec(String spec) {
        return LlmChoice.parse(spec).spec();
    }

    public static String plainSpec(String spec) {
        return LlmChoice.parse(spec).asChat().text();
    }

    public static String skillOf(String spec) {
        return LlmChoice.parse(spec).skill();
    }

    public String cliName() {
        return cliName;
    }
}
