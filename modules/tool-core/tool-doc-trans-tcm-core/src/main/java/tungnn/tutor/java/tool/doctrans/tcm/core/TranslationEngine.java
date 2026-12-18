package tungnn.tutor.java.tool.doctrans.tcm.core;

import tungnn.tutor.java.ai.config.ClaudeEngineSpec;
import tungnn.tutor.java.ai.config.LlmSpec;

public enum TranslationEngine {
    LLM("llm"),
    CLAUDE_SKILL("claude-skill"),
    CLAUDE_SESSION("claude-session");

    private final String cliName;

    TranslationEngine(String cliName) {
        this.cliName = cliName;
    }

    public static TranslationEngine ofSpec(String spec) {
        var head = ClaudeEngineSpec.engineOf(spec);
        for (var engine : values()) {
            if (engine != LLM && engine.cliName.equals(head)) {
                return engine;
            }
        }
        return LLM;
    }

    public static boolean isEngineSpec(String spec) {
        return ofSpec(spec) != LLM;
    }

    // claude-skill and claude-session take the model and effort of a plain claude-chat spec
    public static LlmSpec claudeSpec(String spec) {
        var engine = ofSpec(spec);
        if (engine == LLM) {
            return LlmSpec.parse(spec);
        }
        return ClaudeEngineSpec.parse(spec, engine.cliName).spec();
    }

    public static String skillOf(String spec) {
        return ofSpec(spec) == CLAUDE_SKILL
                ? ClaudeEngineSpec.parse(spec, CLAUDE_SKILL.cliName).skill()
                : null;
    }

    public String cliName() {
        return cliName;
    }
}
