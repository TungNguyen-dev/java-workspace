package tungnn.tutor.java.sample.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.Usage;
import java.util.stream.Collectors;

public final class AnthropicSampleUtils {

    public static final String DEFAULT_MODEL = "claude-opus-5-6";

    private static final String API_KEY_ENV = "ANTHROPIC_API_KEY";

    private AnthropicSampleUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static AnthropicClient clientFromEnv() {
        requireApiKey(System.getenv(API_KEY_ENV));
        // fromEnv() also honours ANTHROPIC_BASE_URL
        return AnthropicOkHttpClient.fromEnv();
    }

    static void requireApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    API_KEY_ENV + " is not set. Export an API key before running a sample; each run is billed.");
        }
    }

    public static String text(Message message) {
        // thinking blocks can come first, so select by type instead of by position
        return message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(block -> block.text())
                .collect(Collectors.joining());
    }

    public static void print(Usage usage) {
        System.out.printf(
                "Tokens: input=%d, output=%d, cacheWrite=%d, cacheRead=%d%n",
                usage.inputTokens(),
                usage.outputTokens(),
                usage.cacheCreationInputTokens().orElse(0L),
                usage.cacheReadInputTokens().orElse(0L));
    }
}
