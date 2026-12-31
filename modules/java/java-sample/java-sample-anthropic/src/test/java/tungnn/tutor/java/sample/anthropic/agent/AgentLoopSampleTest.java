package tungnn.tutor.java.sample.anthropic.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.tool.ToolUseSample;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class AgentLoopSampleTest {

    @Test
    void stopsAtTheTurnLimitWithAnAppendOnlyHistory() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("agent/tool-use.json")))) {
            var result = run(stub, 3);

            assertThat(result.outcome()).isEqualTo(AgentLoopSample.Outcome.TURN_LIMIT);
            assertThat(result.turns()).isEqualTo(3);
            assertThat(stub.requests()).hasSize(3);
            var second = AnthropicTestUtils.body(stub.requests().get(1));
            var third = AnthropicTestUtils.body(stub.requests().get(2));
            assertThat(third.path("tools")).isEqualTo(second.path("tools"));
            assertThat(third.path("system")).isEqualTo(second.path("system"));
            assertThat(third.path("messages")).hasSize(5);
            for (int i = 0; i < second.path("messages").size(); i++) {
                assertThat(third.path("messages").path(i))
                        .isEqualTo(second.path("messages").path(i));
            }
        }
    }

    @Test
    void reportsATruncatedAnswerInsteadOfCompleting() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("agent/max-tokens.json")))) {
            assertThat(run(stub, 3).outcome()).isEqualTo(AgentLoopSample.Outcome.TRUNCATED);
        }
    }

    @Test
    void completesOnEndTurn() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("agent/end-turn.json")))) {
            var result = run(stub, 3);

            assertThat(result)
                    .isEqualTo(new AgentLoopSample.Result(AgentLoopSample.Outcome.COMPLETED, "Oslo is at UTC+1.", 1));
        }
    }

    private static AgentLoopSample.Result run(StubServer stub, int maxTurns) {
        return AgentLoopSample.run(
                AnthropicTestUtils.client(stub.baseUrl()),
                "Oslo offset?",
                ToolUseSample.tools(),
                ToolUseSample.handlers(),
                maxTurns);
    }
}
