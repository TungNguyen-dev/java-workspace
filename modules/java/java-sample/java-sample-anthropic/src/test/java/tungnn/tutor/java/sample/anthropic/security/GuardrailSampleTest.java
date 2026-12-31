package tungnn.tutor.java.sample.anthropic.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class GuardrailSampleTest {

    @Test
    void cancelsOnlyAfterConfirmation() {
        var cancelled = new ArrayList<String>();

        var results = run(GuardrailSample.Role.SUPPORT, false, cancelled);
        assertThat(cancelled).isEmpty();
        assertThat(results).hasSize(2);
        assertThat(results.path(1).path("is_error").asBoolean()).isTrue();

        run(GuardrailSample.Role.SUPPORT, true, cancelled);
        assertThat(cancelled).containsExactly("A-1001");
    }

    @Test
    void refusesAToolOutsideTheGrantEvenWhenTheModelCallsIt() {
        var cancelled = new ArrayList<String>();

        var results = run(GuardrailSample.Role.VIEWER, true, cancelled);

        assertThat(cancelled).isEmpty();
        assertThat(results.path(1).path("is_error").asBoolean()).isTrue();
        assertThat(GuardrailSample.grantedTools(GuardrailSample.Role.VIEWER)).containsExactly("lookup_order");
    }

    private static JsonNode run(GuardrailSample.Role role, boolean confirm, List<String> cancelled) {
        var replies = new ArrayList<>(List.of("security/tool-use-cancel.json", "security/final.json"));
        try (var server =
                ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(replies.removeFirst())))) {
            GuardrailSample.run(
                    AnthropicTestUtils.client(server.baseUrl()), role, "Cancel A-1001", id -> confirm, cancelled);
            var first = AnthropicTestUtils.body(server.requests().getFirst());
            assertThat(first.path("tools"))
                    .hasSize(GuardrailSample.grantedTools(role).size());
            var messages = AnthropicTestUtils.body(server.requests().getLast()).path("messages");
            assertThat(messages.path(1)
                            .path("content")
                            .path(0)
                            .path("signature")
                            .asText())
                    .isEqualTo("sig-1");
            return messages.path(2).path("content");
        }
    }
}
