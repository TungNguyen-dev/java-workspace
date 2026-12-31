package tungnn.tutor.java.sample.anthropic.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class WorkflowPatternsSampleTest {

    @Test
    void chainsTheOutlineIntoTheSecondStep() {
        try (var stub = replies("agent/end-turn.json")) {
            WorkflowPatternsSample.chain(AnthropicTestUtils.client(stub.baseUrl()), "Time zones");

            assertThat(prompt(stub.requests().getLast())).isEqualTo("Oslo is at UTC+1.");
        }
    }

    @Test
    void routesToTheSpecialistPrompt() {
        try (var stub = replies("agent/route.json", "agent/end-turn.json")) {
            WorkflowPatternsSample.route(AnthropicTestUtils.client(stub.baseUrl()), "Charged twice?");

            assertThat(AnthropicTestUtils.body(stub.requests().getLast())
                            .path("system")
                            .asText())
                    .contains("billing specialist");
            assertThat(WorkflowPatternsSample.parseRoute("no idea")).isEqualTo(WorkflowPatternsSample.Route.GENERAL);
        }
    }

    @Test
    void runsOneRequestPerAspect() {
        try (var stub = replies("agent/end-turn.json")) {
            var reviews = WorkflowPatternsSample.parallel(
                    AnthropicTestUtils.client(stub.baseUrl()), "code", List.of("bugs", "style"));

            assertThat(reviews).hasSize(2);
            assertThat(stub.requests())
                    .extracting(request ->
                            AnthropicTestUtils.body(request).path("system").asText())
                    .anyMatch(system -> system.contains("bugs"))
                    .anyMatch(system -> system.contains("style"));
        }
    }

    @Test
    void orchestratesWorkersFromAStructuredPlan() {
        try (var stub = replies("agent/plan.json", "agent/end-turn.json")) {
            WorkflowPatternsSample.orchestrate(AnthropicTestUtils.client(stub.baseUrl()), "Compare");

            assertThat(stub.requests()).hasSize(4);
            assertThat(AnthropicTestUtils.body(stub.requests().getFirst())
                            .path("output_config")
                            .path("format")
                            .path("type")
                            .asText())
                    .isEqualTo("json_schema");
            assertThat(AnthropicTestUtils.body(stub.requests().getFirst())
                            .path("output_config")
                            .path("effort")
                            .asText())
                    .isEqualTo("low");
            assertThat(stub.requests().subList(1, 3))
                    .extracting(WorkflowPatternsSampleTest::prompt)
                    .containsExactlyInAnyOrder("one", "two");
        }
    }

    @Test
    void revisesUntilTheEvaluatorPasses() {
        try (var stub = replies(
                "agent/end-turn.json", "agent/verdict-fail.json", "agent/end-turn.json", "agent/verdict-pass.json")) {
            var draft = WorkflowPatternsSample.evaluateAndOptimize(
                    AnthropicTestUtils.client(stub.baseUrl()), "Define JVM", "Mentions bytecode", 3);

            assertThat(draft.accepted()).isTrue();
            assertThat(draft.rounds()).isEqualTo(2);
            assertThat(prompt(stub.requests().get(2))).contains("Mention bytecode.");
        }
    }

    // the last fixture repeats once the list is used up
    private static StubServer replies(String... fixtures) {
        var calls = new AtomicInteger();
        return StubServer.start(request -> StubServer.Reply.ok(
                FixtureUtils.read(fixtures[Math.min(calls.getAndIncrement(), fixtures.length - 1)])));
    }

    private static String prompt(StubServer.Request request) {
        return AnthropicTestUtils.body(request)
                .path("messages")
                .path(0)
                .path("content")
                .asText();
    }
}
