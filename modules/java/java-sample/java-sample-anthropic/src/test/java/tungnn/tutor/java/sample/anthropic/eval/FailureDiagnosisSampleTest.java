package tungnn.tutor.java.sample.anthropic.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.sample.anthropic.eval.FailureDiagnosisSample.Diagnosis;
import tungnn.tutor.java.sample.anthropic.eval.FailureDiagnosisSample.Failure;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class FailureDiagnosisSampleTest {

    @Test
    void acceptsAValidAnswerAndKeepsTheRequestId() {
        assertThat(triage(200, "eval/priority.json")).isEqualTo(new Diagnosis(Failure.NONE, "req_01", "high"));
    }

    @Test
    void reportsStopReasonFailures() {
        assertThat(triage(200, "eval/truncated.json").failure()).isEqualTo(Failure.TRUNCATED);
        assertThat(triage(200, "message-refusal.json"))
                .isEqualTo(new Diagnosis(Failure.REFUSED, "req_01", "category: cyber"));
        assertThat(triage(200, "eval/schema-failed.json").failure()).isEqualTo(Failure.SCHEMA_MISMATCH);
        assertThat(triage(200, "eval/tool-use.json").failure()).isEqualTo(Failure.OTHER_STOP_REASON);
    }

    @Test
    void reportsAnswersThatDoNotMatchTheSchema() {
        assertThat(triage(200, "eval/priority-unknown.json").detail()).isEqualTo("unexpected priority 'urgent'");
        assertThat(triage(200, "eval/priority-prose.json").failure()).isEqualTo(Failure.SCHEMA_MISMATCH);
    }

    @Test
    void reportsApiErrorsWithTheRequestId() {
        assertThat(triage(400, "eval/error.json"))
                .isEqualTo(new Diagnosis(Failure.API_ERROR, "req_01", "400 invalid_request_error"));
    }

    @Test
    void returnsAToolErrorToTheModel() {
        var responses = new ArrayDeque<>(List.of("eval/tool-use.json", "eval/tool-answer.json"));
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read(responses.pop())))) {
            var diagnosis = ask(stub, orderId -> {
                throw new IllegalArgumentException("No order " + orderId);
            });

            assertThat(diagnosis.failure()).isEqualTo(Failure.TOOL_ERROR);
            assertThat(diagnosis.detail()).isEqualTo("No order ORD-9999 | answer: I could not find that order.");
            var messages = AnthropicTestUtils.body(stub.requests().get(1)).path("messages");
            assertThat(messages).hasSize(3);
            assertThat(messages.at("/1/content/0/signature").asText()).isEqualTo("sig-1");
            var result = messages.at("/2/content/0");
            assertThat(result.path("tool_use_id").asText()).isEqualTo("toolu_01");
            assertThat(result.path("is_error").asBoolean()).isTrue();
        }
    }

    @Test
    void answersWithoutFailureWhenTheToolSucceeds() {
        var responses = new ArrayDeque<>(List.of("eval/tool-use.json", "eval/tool-answer.json"));
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read(responses.pop())))) {
            assertThat(ask(stub, orderId -> "shipped").failure()).isEqualTo(Failure.NONE);
        }
    }

    private static Diagnosis ask(StubServer stub, Function<String, String> orderStatus) {
        return FailureDiagnosisSample.askWithTool(
                AnthropicTestUtils.client(stub.baseUrl()), "Where is ORD-9999?", orderStatus, 1024);
    }

    private static Diagnosis triage(int status, String fixture) {
        try (var server = ScriptedServer.start(request ->
                ScriptedServer.Reply.json(status, FixtureUtils.read(fixture), Map.of("request-id", "req_01")))) {
            return FailureDiagnosisSample.triage(AnthropicTestUtils.client(server.baseUrl()), "broken", 1024);
        }
    }
}
