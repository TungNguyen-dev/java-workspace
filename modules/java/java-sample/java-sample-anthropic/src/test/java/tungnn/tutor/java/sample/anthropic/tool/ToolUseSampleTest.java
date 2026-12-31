package tungnn.tutor.java.sample.anthropic.tool;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class ToolUseSampleTest {

    @Test
    void answersParallelCallsInOneUserMessageAndFlagsFailures() {
        var calls = new AtomicInteger();
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read(
                calls.getAndIncrement() == 0 ? "tool/tool-use-parallel.json" : "tool/answer.json")))) {
            var response = ToolUseSample.ask(AnthropicTestUtils.client(stub.baseUrl()), "Weather?");

            assertThat(AnthropicSampleUtils.text(response)).isEqualTo("Hanoi is warm.");
            var first = AnthropicTestUtils.body(stub.requests().getFirst());
            assertThat(first.path("tool_choice").path("type").asText()).isEqualTo("auto");
            assertThat(first.path("tools").path(0).path("strict").asBoolean()).isTrue();
            assertThat(first.path("tools")
                            .path(0)
                            .path("input_schema")
                            .path("additionalProperties")
                            .asBoolean(true))
                    .isFalse();

            var messages = AnthropicTestUtils.body(stub.requests().getLast()).path("messages");
            assertThat(messages).hasSize(3);
            assertThat(messages.path(1)
                            .path("content")
                            .path(0)
                            .path("signature")
                            .asText())
                    .isEqualTo("sig-1");
            var results = messages.path(2).path("content");
            assertThat(results).hasSize(2);
            assertThat(results.path(0).path("tool_use_id").asText()).isEqualTo("toolu_01");
            assertThat(results.path(0).path("content").asText()).isEqualTo("31 C, humid");
            assertThat(results.path(0).path("is_error").asBoolean()).isFalse();
            assertThat(results.path(1).path("tool_use_id").asText()).isEqualTo("toolu_02");
            assertThat(results.path(1).path("is_error").asBoolean()).isTrue();
            assertThat(results.path(1).path("content").asText()).contains("Atlantis", "Known cities");
        }
    }
}
