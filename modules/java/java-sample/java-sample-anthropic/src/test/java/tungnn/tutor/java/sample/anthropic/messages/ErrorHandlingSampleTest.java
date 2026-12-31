package tungnn.tutor.java.sample.anthropic.messages;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.sample.anthropic.messages.ErrorHandlingSample.Status;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class ErrorHandlingSampleTest {

    @Test
    void reportsRateLimitWithRetryAfter() {
        try (var server = ScriptedServer.start(request -> ScriptedServer.Reply.json(
                429, FixtureUtils.read("error-rate-limit.json"), Map.of("retry-after", "7")))) {
            var result = ErrorHandlingSample.ask(AnthropicTestUtils.client(server.baseUrl()), "hi", 1024);

            assertThat(result.status()).isEqualTo(Status.RATE_LIMITED);
            assertThat(result.detail()).isEqualTo("retry-after: 7");
            assertThat(server.requests()).hasSize(1);
        }
    }

    @Test
    void reportsOverloadedAndOtherErrors() {
        assertThat(askStub(529, "error-overloaded.json")).isEqualTo(Status.OVERLOADED);
        assertThat(askStub(500, "error-overloaded.json")).isEqualTo(Status.SERVER_ERROR);
        assertThat(askStub(400, "error-rate-limit.json")).isEqualTo(Status.API_ERROR);
    }

    @Test
    void retriesAnOverloadedRequest() {
        var calls = new AtomicInteger();
        try (var server = ScriptedServer.start(request -> calls.getAndIncrement() == 0
                ? ScriptedServer.Reply.json(
                        529, FixtureUtils.read("error-overloaded.json"), Map.of("retry-after-ms", "1"))
                : ScriptedServer.Reply.json(FixtureUtils.read("message.json")))) {
            var client =
                    ErrorHandlingSample.tuned(AnthropicTestUtils.client(server.baseUrl()), 1, Duration.ofSeconds(5));

            var result = ErrorHandlingSample.ask(client, "hi", 1024);

            assertThat(result.status()).isEqualTo(Status.COMPLETED);
            assertThat(server.requests()).hasSize(2);
        }
    }

    @Test
    void distinguishesStopReasons() {
        assertThat(askStub(200, "message.json")).isEqualTo(Status.COMPLETED);
        assertThat(askStub(200, "message-max-tokens.json")).isEqualTo(Status.TRUNCATED);
        assertThat(askStub(200, "message-refusal.json")).isEqualTo(Status.REFUSED);
    }

    @Test
    void sendsTheRequestedOutputLimit() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("message.json")))) {
            ErrorHandlingSample.ask(AnthropicTestUtils.client(stub.baseUrl()), "hi", 64);

            assertThat(AnthropicTestUtils.body(stub.requests().getFirst())
                            .path("max_tokens")
                            .asLong())
                    .isEqualTo(64);
        }
    }

    private static Status askStub(int status, String fixture) {
        try (var stub = StubServer.start(request -> new StubServer.Reply(status, FixtureUtils.read(fixture)))) {
            return ErrorHandlingSample.ask(AnthropicTestUtils.client(stub.baseUrl()), "hi", 1024)
                    .status();
        }
    }
}
