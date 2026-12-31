package tungnn.tutor.java.sample.anthropic.messages;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class BasicMessageSampleTest {

    @Test
    void sendsPromptAndReadsTextAfterThinking() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("message.json")))) {
            var message = BasicMessageSample.ask(AnthropicTestUtils.client(stub.baseUrl()), "What is a record?");

            assertThat(AnthropicSampleUtils.text(message)).isEqualTo("A record is an immutable data carrier.");
            var request = stub.requests().getFirst();
            assertThat(request.path()).isEqualTo("/v1/messages");
            var body = AnthropicTestUtils.body(request);
            assertThat(body.path("model").asText()).isEqualTo(AnthropicSampleUtils.DEFAULT_MODEL);
            assertThat(body.path("max_tokens").asLong()).isEqualTo(1024);
            assertThat(body.path("system").asText()).isNotBlank();
            assertThat(body.path("output_config").path("effort").asText()).isEqualTo("low");
            assertThat(body.path("messages").path(0).path("content").asText()).isEqualTo("What is a record?");
        }
    }
}
