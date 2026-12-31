package tungnn.tutor.java.sample.anthropic.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class TokenCostSampleTest {

    @Test
    void countsTokensForSystemAndPrompt() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok("{\"input_tokens\": 321}"))) {
            var tokens = TokenCostSample.countTokens(AnthropicTestUtils.client(stub.baseUrl()), "system", "prompt");

            assertThat(tokens).isEqualTo(321);
            var request = stub.requests().getFirst();
            assertThat(request.path()).isEqualTo("/v1/messages/count_tokens");
            assertThat(AnthropicTestUtils.body(request).path("system").asText()).isEqualTo("system");
        }
    }

    @Test
    void marksTheSystemPromptForCachingAndPricesUsage() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("message-cached.json")))) {
            var message = TokenCostSample.askWithCachedSystem(
                    AnthropicTestUtils.client(stub.baseUrl()), "stable system prompt", "prompt");

            var system = AnthropicTestUtils.body(stub.requests().getFirst()).path("system");
            assertThat(system.path(0).path("cache_control").path("type").asText())
                    .isEqualTo("ephemeral");
            // 1000 * 4 + 2000 * 5 + 10000 * 0.20 + 500 * 20 = 26000 micro-dollars
            assertThat(TokenCostSample.estimateCost(AnthropicSampleUtils.DEFAULT_MODEL, message.usage()))
                    .isEqualByComparingTo("0.026");
            assertThatThrownBy(() -> TokenCostSample.estimateCost("unknown", message.usage()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void pricesEveryModelOfTheTierSample() {
        assertThat(TokenCostSample.EXAMPLE_PRICES).containsOnlyKeys(ModelTierSample.MODELS);
    }
}
