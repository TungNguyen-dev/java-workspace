package tungnn.tutor.java.tool.meddoc.core;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

public enum TranslateEngine {
    LLM("llm"),
    CLAUDE_SKILL("claude-skill");

    private final String cliName;

    TranslateEngine(String cliName) {
        this.cliName = cliName;
    }

    public String cliName() {
        return cliName;
    }

    public static TranslateEngine parse(String text) {
        var normalized = text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replace('_', '-');
        return Arrays.stream(values())
                .filter(engine -> engine.cliName.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown translate engine '" + text
                        + "', expected one of: "
                        + Arrays.stream(values()).map(TranslateEngine::cliName).collect(Collectors.joining(", "))));
    }
}
