package tungnn.tutor.java.ai.config;

import java.util.Locale;
import tungnn.tutor.java.claude.cli.ClaudeCliUtils;

public record ClaudeEngineSpec(String engine, String skill, LlmSpec spec) {
    public static final String SKILL_ENGINE = "claude-skill";
    public static final String SESSION_ENGINE = "claude-session";
    public static final String SKILL_SEPARATOR = "/";

    public static String engineOf(String text) {
        var head = headOf(text);
        var slash = head.indexOf(SKILL_SEPARATOR);
        return (slash < 0 ? head : head.substring(0, slash)).strip().toLowerCase(Locale.ROOT);
    }

    public static ClaudeEngineSpec parse(String text, String engine) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("LLM spec must not be blank");
        }
        var head = headOf(text);
        var slash = head.indexOf(SKILL_SEPARATOR);
        var name = (slash < 0 ? head : head.substring(0, slash)).strip().toLowerCase(Locale.ROOT);
        if (!name.equals(engine)) {
            throw new IllegalArgumentException("'" + text + "' is not a " + engine + " spec");
        }
        String skill = null;
        if (slash >= 0) {
            if (!SKILL_ENGINE.equals(engine)) {
                throw new IllegalArgumentException(engine + " does not take a skill: '" + text + "'");
            }
            skill = ClaudeCliUtils.skillName(head.substring(slash + 1));
        }
        var colon = text.indexOf(':');
        var chat = LlmProvider.CLAUDE_CHAT.specName() + (colon < 0 ? "" : text.substring(colon));
        return new ClaudeEngineSpec(engine, skill, LlmSpec.parse(chat));
    }

    private static String headOf(String text) {
        if (text == null) {
            return "";
        }
        var stripped = text.strip();
        var colon = stripped.indexOf(':');
        return colon < 0 ? stripped : stripped.substring(0, colon);
    }
}
