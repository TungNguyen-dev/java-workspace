package tungnn.tutor.java.ai.config;

import java.util.Arrays;
import java.util.List;
import tungnn.tutor.java.claude.config.ClaudeModels;

public enum LlmModel {
    CLAUDE_CHAT_OPUS(LlmProvider.CLAUDE_CHAT, "opus-5.5"),
    CLAUDE_CHAT_SONNET(LlmProvider.CLAUDE_CHAT, "sonnet-5.5"),
    CLAUDE_CHAT_HAIKU(LlmProvider.CLAUDE_CHAT, "haiku-5.5"),
    CLAUDE_CHAT_FABLE(LlmProvider.CLAUDE_CHAT, "fable-5.2"),
    CLAUDE_SKILL_OPUS(ClaudeEngineSpec.SKILL_ENGINE, "opus-5.5"),
    CLAUDE_SKILL_SONNET(ClaudeEngineSpec.SKILL_ENGINE, "sonnet-5.5"),
    CLAUDE_SKILL_HAIKU(ClaudeEngineSpec.SKILL_ENGINE, "haiku-5.5"),
    CLAUDE_SKILL_FABLE(ClaudeEngineSpec.SKILL_ENGINE, "fable-5.2"),
    CLAUDE_SESSION_OPUS(ClaudeEngineSpec.SESSION_ENGINE, "opus-5.5"),
    CLAUDE_SESSION_SONNET(ClaudeEngineSpec.SESSION_ENGINE, "sonnet-5.5"),
    CLAUDE_SESSION_HAIKU(ClaudeEngineSpec.SESSION_ENGINE, "haiku-5.5"),
    CLAUDE_SESSION_FABLE(ClaudeEngineSpec.SESSION_ENGINE, "fable-5.2"),
    ANTHROPIC_OPUS(LlmProvider.ANTHROPIC, ClaudeModels.OPUS),
    ANTHROPIC_SONNET(LlmProvider.ANTHROPIC, ClaudeModels.SONNET),
    ANTHROPIC_HAIKU(LlmProvider.ANTHROPIC, ClaudeModels.HAIKU),
    ANTHROPIC_FABLE(LlmProvider.ANTHROPIC, ClaudeModels.FABLE),
    DEEPSEEK_FLASH(LlmProvider.DEEPSEEK, "deepseek-flash"),
    GEMINI_FLASH(LlmProvider.GOOGLE_GENAI, "gemini-3.8-flash"),
    OLLAMA_QWEN3_8B(LlmProvider.OLLAMA, "qwen3:8b"),
    OLLAMA_OPENAI_QWEN25_3B(LlmProvider.OLLAMA_OPENAI, "qwen2.5:3b");

    public static final String EFFORT = "medium";

    private final LlmProvider provider;
    private final String head;
    private final String model;

    LlmModel(LlmProvider provider, String model) {
        this(provider, provider.specName(), model);
    }

    // claude-skill and claude-session run the Claude CLI, so they share the claude-chat provider
    LlmModel(String engine, String model) {
        this(LlmProvider.CLAUDE_CHAT, engine, model);
    }

    LlmModel(LlmProvider provider, String head, String model) {
        this.provider = provider;
        this.head = head;
        this.model = model;
    }

    public LlmProvider provider() {
        return provider;
    }

    public String model() {
        return model;
    }

    public boolean engine() {
        return !head.equals(provider.specName());
    }

    public String spec() {
        var base = head + ":" + model;
        return provider == LlmProvider.CLAUDE_CHAT ? base + "@" + EFFORT : base;
    }

    public static List<String> specs() {
        return Arrays.stream(values())
                .filter(m -> !m.engine())
                .map(LlmModel::spec)
                .toList();
    }

    public static List<String> engineSpecs(String engine) {
        return Arrays.stream(values())
                .filter(m -> m.engine() && m.head.equals(engine))
                .map(LlmModel::spec)
                .toList();
    }

    public static String typeOf(List<String> options) {
        return "enum:" + String.join("|", options);
    }
}
