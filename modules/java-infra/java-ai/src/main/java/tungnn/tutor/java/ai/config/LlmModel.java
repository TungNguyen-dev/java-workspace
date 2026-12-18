package tungnn.tutor.java.ai.config;

import com.anthropic.models.messages.Model;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum LlmModel {
    CLAUDE_CHAT_OPUS_5_5("claude-chat-opus-5.5", LlmProvider.CLAUDE_CHAT, "opus-5.5"),
    CLAUDE_CHAT_SONNET_5_5("claude-chat-sonnet-5.5", LlmProvider.CLAUDE_CHAT, "sonnet-5.5"),
    CLAUDE_CHAT_HAIKU_5_5("claude-chat-haiku-5.5", LlmProvider.CLAUDE_CHAT, "haiku-5.5"),
    CLAUDE_CHAT_FABLE_5_2("claude-chat-fable-5.2", LlmProvider.CLAUDE_CHAT, "fable-5.2"),
    CLAUDE_SKILL_OPUS_5_5("claude-skill-opus-5.5", LlmModel.SKILL_ENGINE, "opus-5.5"),
    CLAUDE_SKILL_SONNET_5_5("claude-skill-sonnet-5.5", LlmModel.SKILL_ENGINE, "sonnet-5.5"),
    CLAUDE_SKILL_HAIKU_5_5("claude-skill-haiku-5.5", LlmModel.SKILL_ENGINE, "haiku-5.5"),
    CLAUDE_SKILL_FABLE_5_2("claude-skill-fable-5.2", LlmModel.SKILL_ENGINE, "fable-5.2"),
    CLAUDE_SESSION_OPUS_5_5("claude-session-opus-5.5", LlmModel.SESSION_ENGINE, "opus-5.5"),
    CLAUDE_SESSION_SONNET_5_5("claude-session-sonnet-5.5", LlmModel.SESSION_ENGINE, "sonnet-5.5"),
    CLAUDE_SESSION_HAIKU_5_5("claude-session-haiku-5.5", LlmModel.SESSION_ENGINE, "haiku-5.5"),
    CLAUDE_SESSION_FABLE_5_2("claude-session-fable-5.2", LlmModel.SESSION_ENGINE, "fable-5.2"),
    ANTHROPIC_OPUS_5_5("anthropic-opus-5.5", LlmProvider.ANTHROPIC, Model.CLAUDE_OPUS_5_5.asString()),
    ANTHROPIC_SONNET_5_5("anthropic-sonnet-5.5", LlmProvider.ANTHROPIC, Model.CLAUDE_SONNET_5_5.asString()),
    ANTHROPIC_HAIKU_5_5("anthropic-haiku-5.5", LlmProvider.ANTHROPIC, Model.CLAUDE_HAIKU_5_5.asString()),
    ANTHROPIC_FABLE_5_2("anthropic-fable-5.2", LlmProvider.ANTHROPIC, Model.CLAUDE_FABLE_5_2.asString()),
    DEEPSEEK_FLASH("deepseek-flash", LlmProvider.DEEPSEEK, "deepseek-flash"),
    GEMINI_3_8_FLASH("gemini-3.8-flash", LlmProvider.GOOGLE_GENAI, "gemini-3.8-flash"),
    OLLAMA_QWEN3_8B("ollama-qwen3-8b", LlmProvider.OLLAMA, "qwen3:8b"),
    OLLAMA_OPENAI_QWEN2_5_3B("ollama-openai-qwen2.5-3b", LlmProvider.OLLAMA_OPENAI, "qwen2.5:3b");

    public static final String SKILL_ENGINE = "claude-skill";
    public static final String SESSION_ENGINE = "claude-session";

    private final String key;
    private final LlmProvider provider;
    private final String engine;
    private final String model;

    LlmModel(String key, LlmProvider provider, String model) {
        this(key, provider, null, model);
    }

    // claude-skill and claude-session run the Claude CLI, so they share the claude-chat provider
    LlmModel(String key, String engine, String model) {
        this(key, LlmProvider.CLAUDE_CHAT, engine, model);
    }

    LlmModel(String key, LlmProvider provider, String engine, String model) {
        this.key = key;
        this.provider = provider;
        this.engine = engine;
        this.model = model;
    }

    public String key() {
        return key;
    }

    public LlmProvider provider() {
        return provider;
    }

    public String model() {
        return model;
    }

    public boolean engine() {
        return engine != null;
    }

    public String engineName() {
        return engine;
    }

    public boolean takesEffort() {
        return provider == LlmProvider.CLAUDE_CHAT;
    }

    public LlmSpec spec(String effort) {
        return new LlmSpec(provider, model, takesEffort() ? effort : null);
    }

    public static LlmModel of(String key) {
        var wanted = key == null ? "" : key.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(m -> m.key.equals(wanted))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown LLM model '" + key + "', expected one of " + allKeys()));
    }

    public static LlmModel chatOf(LlmModel model) {
        return Arrays.stream(values())
                .filter(m -> !m.engine() && m.provider == LlmProvider.CLAUDE_CHAT && m.model.equals(model.model))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No claude-chat model for " + model.key));
    }

    public static List<String> keys() {
        return Arrays.stream(values()).filter(m -> !m.engine()).map(LlmModel::key).toList();
    }

    public static List<String> engineKeys(String engine) {
        return Arrays.stream(values())
                .filter(m -> m.engine() && m.engine.equals(engine))
                .map(LlmModel::key)
                .toList();
    }

    public static String typeOf(List<String> options) {
        return "enum:" + String.join("|", options);
    }

    private static List<String> allKeys() {
        return Arrays.stream(values()).map(LlmModel::key).toList();
    }
}
