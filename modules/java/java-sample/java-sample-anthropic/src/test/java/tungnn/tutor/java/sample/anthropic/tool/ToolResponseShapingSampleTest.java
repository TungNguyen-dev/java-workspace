package tungnn.tutor.java.sample.anthropic.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.agent.AgentLoopSample;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class ToolResponseShapingSampleTest {

    @Test
    void pagesResultsAndOmitsInternalFields() {
        var calls = new AtomicInteger();
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(
                FixtureUtils.read(calls.getAndIncrement() == 0 ? "tool/tool-use-search.json" : "tool/answer.json")))) {
            AgentLoopSample.run(
                    AnthropicTestUtils.client(stub.baseUrl()),
                    "Open orders?",
                    List.of(ToolResponseShapingSample.tool()),
                    ToolResponseShapingSample.handlers(),
                    3);

            var result = AnthropicTestUtils.body(stub.requests().getLast())
                    .path("messages")
                    .path(2)
                    .path("content")
                    .path(0)
                    .path("content")
                    .asText();
            assertThat(result)
                    .contains("A-1001 | Lan | 12.50 USD", "1-3 of 4", "offset=3")
                    .doesNotContain("trace-", "A-1005");
        }
    }

    @Test
    void returnsTheLastPageAndActionableErrors() {
        assertThat(ToolResponseShapingSample.search(Map.of("status", "open", "offset", 3)))
                .startsWith("A-1005\n")
                .doesNotContain("Call again");
        assertThat(ToolResponseShapingSample.search(Map.of("status", "open", "offset", 9)))
                .contains("total 4");
        assertThatThrownBy(() -> ToolResponseShapingSample.search(Map.of("status", "lost")))
                .hasMessageContaining("open, shipped, cancelled");
    }
}
