package tungnn.tutor.java.tool.tcmbooktrans.core;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

public enum TranslateEngine {
    LLM("llm"),
    CLAUDE_SKILL("claude-skill"),
    CLAUDE_SESSION("claude-session");

    public static final String ENV = "MEDDOC_TRANSLATE_ENGINE";

    private final String cliName;

    TranslateEngine(String cliName) {
        this.cliName = cliName;
    }

    public String cliName() {
        return cliName;
    }

    public static TranslateEngine fromEnv(UnaryOperator<String> env) {
        var raw = env.apply(ENV);
        if (raw == null || raw.isBlank()) {
            return LLM;
        }
        try {
            return parse(raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid value for " + ENV + ": " + e.getMessage(), e);
        }
    }

    public static TranslateEngine parse(String text) {
        var normalized =
                text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replace('_', '-');
        return Arrays.stream(values())
                .filter(engine -> engine.cliName.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown translate engine '" + text
                        + "', expected one of: "
                        + Arrays.stream(values()).map(TranslateEngine::cliName).collect(Collectors.joining(", "))));
    }
}
