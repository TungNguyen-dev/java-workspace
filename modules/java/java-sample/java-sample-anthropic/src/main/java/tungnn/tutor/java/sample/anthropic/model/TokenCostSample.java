package tungnn.tutor.java.sample.anthropic.model;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCountTokensParams;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.Usage;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class TokenCostSample {

    public record ModelPrice(BigDecimal input, BigDecimal cacheWrite, BigDecimal cacheRead, BigDecimal output) {
        static ModelPrice of(String input, String cacheWrite, String cacheRead, String output) {
            return new ModelPrice(
                    new BigDecimal(input),
                    new BigDecimal(cacheWrite),
                    new BigDecimal(cacheRead),
                    new BigDecimal(output));
        }
    }

    // EXAMPLE ONLY: USD per million tokens (5-minute cache writes), copied by hand and going stale.
    // Check https://platform.claude.com/docs/en/about-claude/pricing before relying on any figure.
    public static final Map<String, ModelPrice> EXAMPLE_PRICES = Map.of(
            "claude-opus-5-6", ModelPrice.of("4", "5", "0.20", "20"),
            "claude-sonnet-5-6", ModelPrice.of("2", "2.50", "0.10", "10"),
            // Haiku 5.5 costs more for prompts over 100,000 tokens; this is the lower band
            "claude-haiku-5-5", ModelPrice.of("0.10", "0.125", "0.01", "0.50"));

    private TokenCostSample() {}

    public static long countTokens(AnthropicClient client, String system, String prompt) {
        var params = MessageCountTokensParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .system(system)
                .addUserMessage(prompt)
                .build();
        return client.messages().countTokens(params).inputTokens();
    }

    public static Message askWithCachedSystem(AnthropicClient client, String system, String prompt) {
        // caching is a prefix match: keep the stable system prompt first and the changing question after it
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .systemOfTextBlockParams(List.of(TextBlockParam.builder()
                        .text(system)
                        .cacheControl(CacheControlEphemeral.builder().build())
                        .build()))
                .addUserMessage(prompt)
                .build();
        return client.messages().create(params);
    }

    public static BigDecimal estimateCost(String model, Usage usage) {
        var price = EXAMPLE_PRICES.get(model);
        if (price == null) {
            throw new IllegalArgumentException("No example price for model " + model);
        }
        // inputTokens excludes cached tokens, which are reported and billed separately
        return cost(usage.inputTokens(), price.input())
                .add(cost(usage.cacheCreationInputTokens().orElse(0L), price.cacheWrite()))
                .add(cost(usage.cacheReadInputTokens().orElse(0L), price.cacheRead()))
                .add(cost(usage.outputTokens(), price.output()));
    }

    private static BigDecimal cost(long tokens, BigDecimal pricePerMillion) {
        return pricePerMillion.multiply(BigDecimal.valueOf(tokens)).movePointLeft(6);
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        // long enough to pass the minimum cacheable prefix (512 tokens on this model)
        var system =
                "You answer questions about Java. " + "Prefer the standard library over dependencies. ".repeat(100);
        System.out.println("Counted input tokens: " + countTokens(client, system, "What is a record?"));
        for (var prompt : List.of("What is a record?", "What is a sealed class?")) {
            var usage = askWithCachedSystem(client, system, prompt).usage();
            AnthropicSampleUtils.print(usage);
            System.out.println("Estimated cost (example prices): $"
                    + estimateCost(AnthropicSampleUtils.DEFAULT_MODEL, usage).toPlainString());
        }
        client.close();
    }
}
