package tungnn.tutor.java.ai.provider;

import com.anthropic.models.messages.Model;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.ollama.api.OllamaModel;

public enum LlmModel {
    CLAUDE_OPUS_5_5("claude-opus-5.5", Model.CLAUDE_OPUS_5_5.asString(), LlmEffort.values()),
    CLAUDE_SONNET_5_5("claude-sonnet-5.5", Model.CLAUDE_SONNET_5_5.asString(), LlmEffort.values()),
    CLAUDE_HAIKU_5_5("claude-haiku-5.5", Model.CLAUDE_HAIKU_5_5.asString(), LlmEffort.values()),
    CLAUDE_FABLE_5_2("claude-fable-5.2", Model.CLAUDE_FABLE_5_2.asString(), LlmEffort.values()),
    DEEPSEEK_V4_FLASH(
            "deepseek-v4-flash", DeepSeekApi.ChatModel.DEEPSEEK_V4_FLASH.getValue(), LlmEffort.HIGH, LlmEffort.MAX),
    GEMINI_3_6_FLASH(
            "gemini-3.6-flash",
            GoogleGenAiChatModel.ChatModel.GEMINI_3_6_FLASH.getValue(),
            LlmEffort.LOW,
            LlmEffort.MEDIUM,
            LlmEffort.HIGH),
    QWEN3_4B("qwen3-4b", OllamaModel.QWEN3_4B.id()),
    QWEN2_5_3B("qwen2.5-3b", OllamaModel.QWEN_2_5_3B.id());

    private final String key;
    private final String id;
    private final Set<LlmEffort> efforts;

    LlmModel(String key, String id, LlmEffort... efforts) {
        this.key = key;
        this.id = id;
        this.efforts = Set.copyOf(Arrays.asList(efforts));
    }

    public String key() {
        return key;
    }

    public String id() {
        return id;
    }

    public Set<LlmEffort> efforts() {
        return efforts;
    }

    public boolean supports(LlmEffort effort) {
        return efforts.contains(effort);
    }

    public static LlmModel[] claude() {
        return new LlmModel[] {CLAUDE_OPUS_5_5, CLAUDE_SONNET_5_5, CLAUDE_HAIKU_5_5, CLAUDE_FABLE_5_2};
    }

    public static LlmModel of(String key) {
        var wanted = key == null ? "" : key.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(m -> m.key.equals(wanted))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException("Unknown LLM model '" + key + "', expected one of " + keys()));
    }

    public static Map<String, List<String>> effortKeysByModel() {
        var result = new LinkedHashMap<String, List<String>>();
        for (var model : values()) {
            result.put(
                    model.key,
                    Arrays.stream(LlmEffort.values())
                            .filter(model::supports)
                            .map(LlmEffort::key)
                            .toList());
        }
        return result;
    }

    public static List<String> keys() {
        return Arrays.stream(values()).map(LlmModel::key).toList();
    }
}
