package tungnn.tutor.java.ai.provider;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public enum LlmProvider {
    // ===== Native Spring AI chat models =====
    OPENAI(ProviderSpec.nativeApi("OPENAI").baseUrl("https://api.openai.com/v1")),
    ANTHROPIC(ProviderSpec.nativeApi("ANTHROPIC")
            .baseUrl("https://api.anthropic.com")
            .models(LlmModel.claude())
            .effort()
            .temperature(1.0)),
    GOOGLE_GENAI(ProviderSpec.nativeApi("GEMINI")
            .extraEnv(ProviderExtraKeys.PROJECT, "GOOGLE_CLOUD_PROJECT")
            .extraEnv(ProviderExtraKeys.LOCATION, "GOOGLE_CLOUD_LOCATION")
            .models(LlmModel.GEMINI_3_6_FLASH)
            .effort()
            .temperature(2.0)),
    OLLAMA(ProviderSpec.nativeApi("OLLAMA")
            .baseUrl("http://localhost:11434")
            .apiKeyOptional()
            .apiKeyEnv(null)
            .baseUrlEnv("OLLAMA_NATIVE_BASE_URL")
            .models(LlmModel.QWEN3_4B)
            .temperature(2.0)),
    DEEPSEEK(ProviderSpec.nativeApi("DEEPSEEK")
            .baseUrl("https://api.deepseek.com")
            .models(LlmModel.DEEPSEEK_V4_FLASH)
            .effort()
            .temperature(2.0)),
    MISTRAL_AI(ProviderSpec.nativeApi("MISTRAL_AI").baseUrl("https://api.mistral.ai")),
    BEDROCK_CONVERSE(ProviderSpec.nativeApi("BEDROCK")
            .apiKeyOptional()
            .apiKeyEnv(null)
            .baseUrlEnv(null)
            .extraEnv(ProviderExtraKeys.REGION, "AWS_REGION")),
    CLAUDE_CLI(claudeCli()),
    // ===== OpenAI-compatible endpoints =====
    HUGGING_FACE(ProviderSpec.openAiCompatible("HF")
            .baseUrl("https://router.huggingface.co/v1")
            .apiKeyEnv("HF_TOKEN")),
    OLLAMA_OPENAI(ProviderSpec.openAiCompatible("OLLAMA")
            .baseUrl("http://localhost:11434/v1")
            .apiKeyOptional()
            .apiKeyEnv("OLLAMA_TOKEN")
            .models(LlmModel.QWEN2_5_3B)),
    GROQ(ProviderSpec.openAiCompatible("GROQ").baseUrl("https://api.groq.com/openai/v1")),
    OPENROUTER(ProviderSpec.openAiCompatible("OPENROUTER").baseUrl("https://openrouter.ai/api/v1")),
    TOGETHER_AI(ProviderSpec.openAiCompatible("TOGETHER").baseUrl("https://api.together.xyz/v1")),
    NVIDIA_NIM(ProviderSpec.openAiCompatible("NVIDIA").baseUrl("https://integrate.api.nvidia.com/v1")),
    PERPLEXITY(ProviderSpec.openAiCompatible("PERPLEXITY").baseUrl("https://api.perplexity.ai")),
    XAI_GROK(ProviderSpec.openAiCompatible("XAI").baseUrl("https://api.x.ai/v1")),
    LM_STUDIO(ProviderSpec.openAiCompatible("LM_STUDIO")
            .baseUrl("http://localhost:1234/v1")
            .apiKeyOptional()),
    VLLM(ProviderSpec.openAiCompatible("VLLM")
            .baseUrl("http://localhost:8000/v1")
            .apiKeyOptional()),
    CUSTOM_OPENAI(ProviderSpec.openAiCompatible("LLM").apiKeyOptional());

    private final ProviderSpec spec;

    LlmProvider(ProviderSpec spec) {
        this.spec = spec;
    }

    private static ProviderSpec claudeCli() {
        return ProviderSpec.nativeApi("CLAUDE_CLI")
                .apiKeyOptional()
                .apiKeyEnv(null)
                .baseUrlEnv(null)
                .extraEnv(ProviderExtraKeys.EXECUTABLE, "CLAUDE_CLI_PATH")
                .extraEnv(ProviderExtraKeys.TIMEOUT_SECONDS, "CLAUDE_CLI_TIMEOUT_SECONDS")
                .extraEnv(ProviderExtraKeys.MAX_TURNS, "CLAUDE_CLI_MAX_TURNS")
                .extraEnv(ProviderExtraKeys.MAX_TOOL_ROUNDS, "CLAUDE_CLI_MAX_TOOL_ROUNDS")
                .models(LlmModel.claude())
                .effort();
    }

    public static List<String> keys() {
        return Arrays.stream(values())
                .filter(p -> !p.models().isEmpty())
                .map(LlmProvider::cliName)
                .toList();
    }

    public static Map<String, List<String>> modelKeysByProvider() {
        var result = new LinkedHashMap<String, List<String>>();
        for (var provider : values()) {
            if (provider.models().isEmpty()) {
                continue;
            }
            result.put(
                    provider.cliName(),
                    provider.models().stream().map(LlmModel::key).toList());
        }
        return result;
    }

    public static LlmProvider from(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("LLM provider must not be blank");
        }
        var normalized = name.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace('.', '_');
        requireNoLegacy(name, normalized);
        return switch (normalized) {
            case "GEMINI", "GOOGLE" -> GOOGLE_GENAI;
            case "HUGGINGFACE", "HF" -> HUGGING_FACE;
            case "MISTRAL" -> MISTRAL_AI;
            case "BEDROCK" -> BEDROCK_CONVERSE;
            case "XAI", "GROK" -> XAI_GROK;
            case "TOGETHER" -> TOGETHER_AI;
            case "NVIDIA" -> NVIDIA_NIM;
            default ->
                Arrays.stream(values())
                        .filter(p -> p.name().equals(normalized))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown LLM provider '%s'. Supported: %s"
                                .formatted(
                                        name,
                                        Arrays.stream(values())
                                                .map(LlmProvider::cliName)
                                                .toList())));
        };
    }

    private static void requireNoLegacy(String name, String normalized) {
        var replacement = switch (normalized) {
            case "CLAUDE_CHAT" -> "";
            case "CLAUDE_SESSION" -> " and select the session with --claude-session or the Claude session field";
            case "CLAUDE_SKILL" -> " and name the skill with --skill or the Skill name field";
            default -> null;
        };
        if (replacement != null) {
            throw new IllegalArgumentException("LLM provider '%s' is no longer supported, use %s%s"
                    .formatted(name.strip(), CLAUDE_CLI.cliName(), replacement));
        }
    }

    public int defaultConcurrency(int fallback) {
        return switch (this) {
            case OLLAMA, OLLAMA_OPENAI, LM_STUDIO, VLLM -> 1;
            case CLAUDE_CLI -> 2;
            case GOOGLE_GENAI, HUGGING_FACE, DEEPSEEK -> 10;
            default -> fallback;
        };
    }

    public String cliName() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public boolean isClaude() {
        return this == ANTHROPIC || isClaudeCli();
    }

    public boolean isClaudeCli() {
        return this == CLAUDE_CLI;
    }

    public List<LlmModel> models() {
        return spec.models();
    }

    public boolean supports(LlmModel model) {
        return spec.models().contains(model);
    }

    public boolean takesEffort() {
        return spec.takesEffort();
    }

    public Double maxTemperature() {
        return spec.maxTemperature();
    }

    public boolean isOpenAiCompatible() {
        return spec.openAiCompatible();
    }

    public Optional<String> defaultBaseUrl() {
        return spec.defaultBaseUrl();
    }

    public boolean apiKeyRequired() {
        return spec.apiKeyRequired();
    }

    public boolean baseUrlRequired() {
        return isOpenAiCompatible() && spec.defaultBaseUrl().isEmpty();
    }

    public Optional<String> apiKeyEnv() {
        return spec.apiKeyEnv();
    }

    public Optional<String> baseUrlEnv() {
        return spec.baseUrlEnv();
    }

    public Map<String, String> extraEnv() {
        return spec.extraEnv();
    }
}
