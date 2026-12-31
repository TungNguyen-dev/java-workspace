package tungnn.tutor.java.sample.anthropic.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class StructuredOutputSampleTest {

    @Test
    void sendsSchemaAndRetriesOnceAfterASchemaFailure() {
        var replies = new ArrayList<>(List.of("prompt/ticket-schema-failed.json", "prompt/ticket.json"));
        try (var server =
                ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(replies.removeFirst())))) {
            var result = StructuredOutputSample.extract(AnthropicTestUtils.client(server.baseUrl()), "Charged twice");

            assertThat(result.status()).isEqualTo(StructuredOutputSample.Status.OK);
            assertThat(result.ticket().category()).isEqualTo("billing");
            assertThat(server.requests()).hasSize(2);
            var format = AnthropicTestUtils.body(server.requests().getFirst())
                    .path("output_config")
                    .path("format");
            assertThat(format.path("type").asText()).isEqualTo("json_schema");
            assertThat(format.path("schema").path("additionalProperties").asBoolean(true))
                    .isFalse();
        }
    }

    @Test
    void neverReturnsATicketItCannotTrust() {
        assertThat(extract("prompt/truncated.json").status()).isEqualTo(StructuredOutputSample.Status.TRUNCATED);
        assertThat(extract("prompt/refusal.json").status()).isEqualTo(StructuredOutputSample.Status.REFUSED);
        assertThat(extract("prompt/ticket-invalid.json").status()).isEqualTo(StructuredOutputSample.Status.INVALID);
        assertThat(extract("prompt/ticket-schema-failed.json").ticket()).isNull();
    }

    private static StructuredOutputSample.Extraction extract(String fixture) {
        try (var server = ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(fixture)))) {
            return StructuredOutputSample.extract(AnthropicTestUtils.client(server.baseUrl()), "email");
        }
    }
}
