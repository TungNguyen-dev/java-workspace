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
                    + (provider == LlmProvider.CLAUDE_CHAT ? "[@<effort>]" : ""));
        }
        model = model.strip();
        effort = effort == null || effort.isBlank() ? null : effort.strip().toLowerCase(Locale.ROOT);
        if (effort != null && provider != LlmProvider.CLAUDE_CHAT) {
            throw new IllegalArgumentException(
                    "Only claude-chat takes an effort, got '" + effort + "' for " + provider);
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
        return withTail(LlmProvider.from(head), tail, text);
    }

    private static LlmSpec withTail(LlmProvider provider, String tail, String text) {
        if (tail == null || tail.isBlank()) {
            throw new IllegalArgumentException("LLM spec '" + text + "' needs a model: " + provider.specName()
                    + ":<model>" + (provider == LlmProvider.CLAUDE_CHAT ? "[@<effort>]" : ""));
        }
        var at = tail.lastIndexOf('@');
        var afterAt = at < 0 ? null : tail.substring(at + 1).strip().toLowerCase(Locale.ROOT);
        if (provider != LlmProvider.CLAUDE_CHAT) {
            var colonPart = tail.substring(tail.lastIndexOf(':') + 1).strip().toLowerCase(Locale.ROOT);
            var givenAfterAt = afterAt != null && EFFORTS.contains(afterAt);
            var givenAfterColon = tail.indexOf(':') >= 0 && EFFORTS.contains(colonPart);
            if (givenAfterAt || givenAfterColon) {
                throw new IllegalArgumentException("Only claude-chat takes an effort, got '"
                        + (givenAfterAt ? afterAt : colonPart) + "' in LLM spec '" + text + "'");
            }
            return new LlmSpec(provider, tail, null);
        }
        var model = at < 0 ? tail : tail.substring(0, at);
        var colon = model.lastIndexOf(':');
        if (colon >= 0) {
            var part = model.substring(colon + 1).strip();
            if (EFFORTS.contains(part.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Write the effort of '" + text
                        + "' as claude-chat:model@effort, e.g. claude-chat:opus@high, not after ':'");
            }
            throw new IllegalArgumentException(
                    "Unknown effort '" + part + "' in LLM spec '" + text + "', expected one of " + EFFORTS);
        }
        if (afterAt != null && !EFFORTS.contains(afterAt)) {
            throw new IllegalArgumentException(
                    "Unknown effort '" + afterAt + "' in LLM spec '" + text + "', expected one of " + EFFORTS);
        }
        return new LlmSpec(provider, model, afterAt);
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
        return provider == LlmProvider.CLAUDE_CHAT;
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
        return effort == null ? text : text + "@" + effort;
    }
}
