package tungnn.tutor.java.sample.anthropic.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.OutputConfig;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class EffortSampleTest {

    @Test
    void sendsOneRequestPerEffortLevel() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("message.json")))) {
            var responses = EffortSample.compare(AnthropicTestUtils.client(stub.baseUrl()), "How long?");

            assertThat(responses.keySet())
                    .containsExactly(OutputConfig.Effort.LOW, OutputConfig.Effort.MEDIUM, OutputConfig.Effort.HIGH);
            assertThat(stub.requests())
                    .extracting(request -> AnthropicTestUtils.body(request)
                            .path("output_config")
                            .path("effort")
                            .asText())
                    .containsExactly("low", "medium", "high");
            assertThat(stub.requests()).allSatisfy(request -> {
                var body = AnthropicTestUtils.body(request);
                assertThat(body.has("thinking")).isFalse();
                assertThat(body.has("temperature")).isFalse();
            });
        }
    }
}
