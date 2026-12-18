package tungnn.tutor.java.ai.config;

import java.util.Arrays;
import java.util.List;

public enum LlmModel {
    CLAUDE_OPUS(LlmProvider.CLAUDE_CHAT, "opus-5.5"),
    CLAUDE_SONNET(LlmProvider.CLAUDE_CHAT, "sonnet-5.5"),
    CLAUDE_HAIKU(LlmProvider.CLAUDE_CHAT, "haiku-5.5"),
    CLAUDE_FABLE(LlmProvider.CLAUDE_CHAT, "fable-5.2"),
    ANTHROPIC_OPUS(LlmProvider.ANTHROPIC, "claude-opus-5-5"),
    ANTHROPIC_SONNET(LlmProvider.ANTHROPIC, "claude-sonnet-5-5"),
    ANTHROPIC_HAIKU(LlmProvider.ANTHROPIC, "claude-haiku-5-5"),
    ANTHROPIC_FABLE(LlmProvider.ANTHROPIC, "claude-fable-5-2"),
    DEEPSEEK_FLASH(LlmProvider.DEEPSEEK, "deepseek-flash"),
    GEMINI_FLASH(LlmProvider.GOOGLE_GENAI, "gemini-3.8-flash"),
    OLLAMA_QWEN3_8B(LlmProvider.OLLAMA, "qwen3:8b"),
    OLLAMA_OPENAI_QWEN25_3B(LlmProvider.OLLAMA_OPENAI, "qwen2.5:3b");

    public static final String EFFORT = "medium";

    private final LlmProvider provider;
    private final String model;

    LlmModel(LlmProvider provider, String model) {
        this.provider = provider;
        this.model = model;
    }

    public LlmProvider provider() {
        return provider;
    }

    public String model() {
        return model;
    }

    public String spec() {
        return spec(provider.specName());
    }

    public static List<String> specs() {
        return Arrays.stream(values()).map(LlmModel::spec).toList();
    }

    // an engine such as claude-skill runs the Claude CLI, so only the claude models apply to it
    public static List<String> engineSpecs(String engine) {
        return Arrays.stream(values())
                .filter(m -> m.provider == LlmProvider.CLAUDE_CHAT)
                .map(m -> m.spec(engine))
                .toList();
    }

    public static String typeOf(List<String> options) {
        return "enum:" + String.join("|", options);
    }

    private String spec(String head) {
        var base = head + ":" + model;
        return provider == LlmProvider.CLAUDE_CHAT ? base + "@" + EFFORT : base;
    }
}
