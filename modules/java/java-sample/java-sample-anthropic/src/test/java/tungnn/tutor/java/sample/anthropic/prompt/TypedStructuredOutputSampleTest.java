package tungnn.tutor.java.sample.anthropic.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class TypedStructuredOutputSampleTest {

    @Test
    void sendsTheClassSchemaAndRetriesOnceAfterASchemaFailure() {
        var replies = new ArrayList<>(List.of("prompt/ticket-schema-failed.json", "prompt/ticket-typed.json"));
        try (var server =
                ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(replies.removeFirst())))) {
            var result =
                    TypedStructuredOutputSample.extract(AnthropicTestUtils.client(server.baseUrl()), "Charged twice");

            assertThat(result.status()).isEqualTo(StructuredOutputSample.Status.OK);
            assertThat(result.ticket())
                    .isEqualTo(new TypedStructuredOutputSample.Ticket(
                            TypedStructuredOutputSample.Category.BILLING,
                            TypedStructuredOutputSample.Urgency.HIGH,
                            "Charged twice."));
            assertThat(server.requests()).hasSize(2);
            var config = AnthropicTestUtils.body(server.requests().getFirst()).path("output_config");
            assertThat(config.path("effort").asText()).isEqualTo("low");
            assertThat(config.path("format").path("type").asText()).isEqualTo("json_schema");
            var schema = config.path("format").path("schema");
            assertThat(schema.path("additionalProperties").asBoolean(true)).isFalse();
            assertThat(schema.path("properties").path("category").path("enum"))
                    .extracting(value -> value.asText())
                    .containsExactlyInAnyOrder("BILLING", "BUG", "OTHER");
        }
    }

    @Test
    void neverReturnsATicketItCannotTrust() {
        assertThat(extract("prompt/truncated.json").status()).isEqualTo(StructuredOutputSample.Status.TRUNCATED);
        assertThat(extract("prompt/refusal.json").status()).isEqualTo(StructuredOutputSample.Status.REFUSED);
        assertThat(extract("prompt/ticket-typed-invalid.json").status())
                .isEqualTo(StructuredOutputSample.Status.INVALID);
        assertThat(extract("prompt/ticket-schema-failed.json").ticket()).isNull();
    }

    @Test
    void streamsTheDeltasAndParsesTheAccumulatedMessage() {
        var deltas = new ArrayList<String>();
        try (var server = sse("prompt/ticket-stream.sse")) {
            var result = TypedStructuredOutputSample.extractStreaming(
                    AnthropicTestUtils.client(server.baseUrl()), "Charged twice", deltas::add);

            assertThat(result.status()).isEqualTo(StructuredOutputSample.Status.OK);
            assertThat(result.ticket().category()).isEqualTo(TypedStructuredOutputSample.Category.BILLING);
            assertThat(String.join("", deltas))
                    .isEqualTo("{\"category\":\"BILLING\",\"urgency\":\"HIGH\",\"summary\":\"Charged twice.\"}");
            assertThat(AnthropicTestUtils.body(server.requests().getFirst())
                            .path("stream")
                            .asBoolean())
                    .isTrue();
        }
    }

    @Test
    void reportsACutStreamAsIncompleteWithoutRetrying() {
        try (var server = sse("prompt/ticket-stream-cut.sse")) {
            var result = TypedStructuredOutputSample.extractStreaming(
                    AnthropicTestUtils.client(server.baseUrl()), "email", delta -> {});

            assertThat(result.status()).isEqualTo(StructuredOutputSample.Status.INCOMPLETE);
            assertThat(result.ticket()).isNull();
            assertThat(server.requests()).hasSize(1);
        }
    }

    @Test
    void reportsAStreamStoppedByMaxTokensAsTruncated() {
        try (var server = sse("prompt/ticket-stream-max-tokens.sse")) {
            var result = TypedStructuredOutputSample.extractStreaming(
                    AnthropicTestUtils.client(server.baseUrl()), "email", delta -> {});

            assertThat(result.status()).isEqualTo(StructuredOutputSample.Status.TRUNCATED);
            assertThat(result.ticket()).isNull();
        }
    }

    private static ScriptedServer sse(String fixture) {
        return ScriptedServer.start(request -> ScriptedServer.Reply.sse(FixtureUtils.read(fixture)));
    }

    private static TypedStructuredOutputSample.Extraction extract(String fixture) {
        try (var server = ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(fixture)))) {
            return TypedStructuredOutputSample.extract(AnthropicTestUtils.client(server.baseUrl()), "email");
        }
    }
}
