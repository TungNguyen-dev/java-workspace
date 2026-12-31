package tungnn.tutor.java.sample.anthropic.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class CitationSampleTest {

    @Test
    void enablesCitationsAndMapsThemToClaims() {
        try (var server = ScriptedServer.start(
                request -> ScriptedServer.Reply.json(FixtureUtils.read("prompt/citations.json")))) {
            var claims = CitationSample.ask(
                    AnthropicTestUtils.client(server.baseUrl()),
                    List.of(new CitationSample.Document("Refund policy", "Shipping is not refunded.")),
                    "Shipping?");

            assertThat(claims).hasSize(2);
            assertThat(claims.getFirst().sources()).isEmpty();
            assertThat(claims.getLast().sources())
                    .containsExactly(new CitationSample.Source("Refund policy", "Shipping is not refunded.", 33, 58));
            var content = AnthropicTestUtils.body(server.requests().getFirst())
                    .path("messages")
                    .path(0)
                    .path("content");
            assertThat(content.path(0).path("citations").path("enabled").asBoolean())
                    .isTrue();
            assertThat(content.path(1).path("text").asText()).isEqualTo("Shipping?");
        }
    }
}
