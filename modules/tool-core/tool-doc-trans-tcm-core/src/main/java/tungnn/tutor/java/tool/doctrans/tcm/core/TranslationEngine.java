package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.Locale;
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
        var head = head(spec);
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

    // claude-skill and claude-session take the model and effort of a plain claude spec
    public static LlmSpec claudeSpec(String spec) {
        var engine = ofSpec(spec);
        if (engine == LLM) {
            return LlmSpec.parse(spec);
        }
        return LlmSpec.parse("claude" + spec.strip().substring(engine.cliName.length()));
    }

    public String cliName() {
        return cliName;
    }

    private static String head(String spec) {
        if (spec == null) {
            return "";
        }
        var text = spec.strip();
        var separator = text.indexOf(':');
        return (separator < 0 ? text : text.substring(0, separator)).strip().toLowerCase(Locale.ROOT);
    }
}
