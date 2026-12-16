package tungnn.tutor.java.ai.config;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record LlmSpec(LlmProvider provider, String model, String effort) {
    public static final List<String> EFFORTS = List.of("low", "medium", "high", "xhigh", "max");
    private static final Pattern SHORT_CLAUDE_MODEL = Pattern.compile("(opus|sonnet|haiku|fable)-(\\d+)\\.(\\d+)");

    public LlmSpec {
        Objects.requireNonNull(provider, "provider must not be null");
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("LLM spec needs a model: " + provider.specName() + ":<model>"
                    + (provider == LlmProvider.CLAUDE_CLI ? "[:<effort>]" : ""));
        }
        model = model.strip();
        effort = effort == null || effort.isBlank() ? null : effort.strip().toLowerCase(Locale.ROOT);
        if (effort != null && provider != LlmProvider.CLAUDE_CLI) {
            throw new IllegalArgumentException("Only claude takes an effort, got '" + effort + "' for " + provider);
        }
        if (provider.isClaude()) {
            model = normalizeClaudeModel(model);
        }
    }

    public LlmSpec(LlmProvider provider, String model) {
        this(provider, model, null);
    }

    public static LlmSpec parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("LLM spec must not be blank");
        }
        var separator = text.indexOf(':');
        var head = (separator < 0 ? text : text.substring(0, separator)).strip().toLowerCase(Locale.ROOT);
        var tail = separator < 0 ? null : text.substring(separator + 1);
        var at = head.indexOf('@');
        var provider = LlmProvider.from(at < 0 ? head : head.substring(0, at));
        if (provider != LlmProvider.CLAUDE_CLI) {
            if (at >= 0) {
                throw new IllegalArgumentException("Unknown LLM provider '" + head + "'");
            }
            return withTail(provider, tail, text);
        }
        if (text.indexOf('@') >= 0) {
            throw new IllegalArgumentException("Write the effort of '" + text + "' as claude:model[:effort], e.g."
                    + " claude:opus:high, without '@'");
        }
        return withTail(provider, tail, text);
    }

    private static LlmSpec withTail(LlmProvider provider, String tail, String text) {
        if (tail == null || tail.isBlank()) {
            throw new IllegalArgumentException("LLM spec '" + text + "' needs a model: " + provider.specName()
                    + ":<model>" + (provider == LlmProvider.CLAUDE_CLI ? "[:<effort>]" : ""));
        }
        var last = tail.lastIndexOf(':');
        var lastPart = tail.substring(last + 1).strip().toLowerCase(Locale.ROOT);
        var effortGiven = EFFORTS.contains(lastPart) && (last >= 0 || provider == LlmProvider.CLAUDE_CLI);
        if (provider != LlmProvider.CLAUDE_CLI) {
            if (effortGiven) {
                throw new IllegalArgumentException(
                        "Only claude takes an effort, got '" + lastPart + "' in LLM spec '" + text + "'");
            }
            return new LlmSpec(provider, tail, null);
        }
        var model = effortGiven ? (last < 0 ? null : tail.substring(0, last)) : tail;
        if (model != null && model.indexOf(':') >= 0) {
            var bad = model.substring(model.lastIndexOf(':') + 1).strip();
            throw new IllegalArgumentException(
                    "Unknown effort '" + bad + "' in LLM spec '" + text + "', expected one of " + EFFORTS);
        }
        return new LlmSpec(provider, model, effortGiven ? lastPart : null);
    }

    public static String normalizeClaudeModel(String model) {
        var matcher = SHORT_CLAUDE_MODEL.matcher(model.strip().toLowerCase(Locale.ROOT));
        return matcher.matches()
                ? "claude-" + matcher.group(1) + "-" + matcher.group(2) + "-" + matcher.group(3)
                : model;
    }

    public static void checkEffort(String source, String effort) {
        if (effort != null
                && !effort.isBlank()
                && !EFFORTS.contains(effort.strip().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException(
                    "Invalid value for " + source + ": '" + effort + "', expected one of " + EFFORTS);
        }
    }

    public boolean isClaudeCli() {
        return provider == LlmProvider.CLAUDE_CLI;
    }

    public boolean isClaude() {
        return provider.isClaude();
    }

    @Override
    public String toString() {
        var text = provider.specName();
        if (model != null) {
            text += ":" + model;
        }
        return effort == null ? text : text + ":" + effort;
    }
}
