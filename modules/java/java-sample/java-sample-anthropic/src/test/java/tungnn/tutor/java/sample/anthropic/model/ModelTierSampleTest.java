package tungnn.tutor.java.sample.anthropic.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class ModelTierSampleTest {

    @Test
    void sendsTheSamePromptToEveryTier() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("message.json")))) {
            var responses = ModelTierSample.compare(AnthropicTestUtils.client(stub.baseUrl()), "classify");

            assertThat(responses).hasSize(3).containsOnlyKeys(ModelTierSample.MODELS);
            assertThat(responses.values())
                    .allSatisfy(message ->
                            assertThat(AnthropicSampleUtils.text(message)).isNotBlank());
            assertThat(stub.requests())
                    .extracting(request ->
                            AnthropicTestUtils.body(request).path("model").asText())
                    .containsExactlyElementsOf(ModelTierSample.MODELS);
        }
    }
}
