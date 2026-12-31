package tungnn.tutor.java.sample.anthropic.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class ToolRunnerSampleTest {

    @Test
    void runsTheAnnotatedToolAndReplaysTheReply() {
        var calls = new AtomicInteger();
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read(
                calls.getAndIncrement() == 0 ? "agent/runner-tool-use.json" : "agent/end-turn.json")))) {
            var messages = ToolRunnerSample.run(AnthropicTestUtils.client(stub.baseUrl()), "2 + 3?", 3);

            assertThat(messages).hasSize(2);
            var tool = AnthropicTestUtils.body(stub.requests().getFirst())
                    .path("tools")
                    .path(0);
            assertThat(tool.path("name").asText()).isEqualTo("add_numbers");
            assertThat(tool.path("strict").asBoolean()).isTrue();
            var history = AnthropicTestUtils.body(stub.requests().getLast()).path("messages");
            assertThat(history.path(1).path("content").path(0).path("signature").asText())
                    .isEqualTo("sig-1");
            var result = history.path(2).path("content").path(0);
            assertThat(result.path("tool_use_id").asText()).isEqualTo("toolu_30");
            assertThat(result.path("content").asText()).isEqualTo("5");
        }
    }
}
