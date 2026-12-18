package tungnn.tutor.java.ai.config;

import java.util.Locale;
import java.util.Objects;
import tungnn.tutor.java.claude.cli.ClaudeCliUtils;

public record LlmChoice(LlmModel model, String skill, String effort) {
    public static final String SKILL_SEPARATOR = "/";
    public static final String EFFORT_SEPARATOR = "@";
    public static final String SYNTAX = "<model-key>[/<skill>][@<effort>]";

    public LlmChoice {
        Objects.requireNonNull(model, "model must not be null");
        if (skill != null && !LlmModel.SKILL_ENGINE.equals(model.engineName())) {
            throw new IllegalArgumentException(model.key() + " does not take a skill, only claude-skill models do");
        }
        effort = effort == null || effort.isBlank() ? null : effort.strip().toLowerCase(Locale.ROOT);
        if (effort != null) {
            if (!model.takesEffort()) {
                throw new IllegalArgumentException(model.key() + " does not take an effort, only claude models do");
            }
            LlmSpec.checkEffort("effort", effort);
        }
    }

    public static LlmChoice parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("LLM model must not be blank, write " + SYNTAX);
        }
        var rest = text.strip();
        String effort = null;
        var at = rest.lastIndexOf(EFFORT_SEPARATOR);
        if (at >= 0) {
            effort = rest.substring(at + 1);
            rest = rest.substring(0, at);
        }
        String skill = null;
        var slash = rest.indexOf(SKILL_SEPARATOR);
        if (slash >= 0) {
            skill = ClaudeCliUtils.skillName(rest.substring(slash + 1));
            rest = rest.substring(0, slash);
        }
        if (rest.indexOf(':') >= 0) {
            throw new IllegalArgumentException("'" + text + "' is a provider:model spec, write " + SYNTAX
                    + " with a key such as " + LlmModel.keys().getFirst());
        }
        return new LlmChoice(LlmModel.of(rest), skill, effort);
    }

    public static String engineOf(String text) {
        if (text == null) {
            return null;
        }
        var key = text.strip();
        for (var separator : new String[] {SKILL_SEPARATOR, EFFORT_SEPARATOR}) {
            var at = key.indexOf(separator);
            key = at < 0 ? key : key.substring(0, at);
        }
        try {
            return LlmModel.of(key).engineName();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public LlmSpec spec() {
        return model.spec(effort);
    }

    public String engine() {
        return model.engineName();
    }

    public LlmChoice asChat() {
        return model.engine() ? new LlmChoice(LlmModel.chatOf(model), null, effort) : this;
    }

    public String text() {
        return model.key()
                + (skill == null ? "" : SKILL_SEPARATOR + skill)
                + (effort == null ? "" : EFFORT_SEPARATOR + effort);
    }
}
