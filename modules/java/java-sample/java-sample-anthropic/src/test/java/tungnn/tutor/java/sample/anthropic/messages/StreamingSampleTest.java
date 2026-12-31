package tungnn.tutor.java.sample.anthropic.messages;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.StopReason;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class StreamingSampleTest {

    @Test
    void emitsDeltasAndAccumulatesTheMessage() {
        try (var server = ScriptedServer.start(request -> ScriptedServer.Reply.sse(FixtureUtils.read("stream.sse")))) {
            var deltas = new ArrayList<String>();

            var message = StreamingSample.stream(AnthropicTestUtils.client(server.baseUrl()), "haiku", deltas::add);

            assertThat(deltas).containsExactly("Bytes ", "run anywhere");
            assertThat(AnthropicSampleUtils.text(message)).isEqualTo("Bytes run anywhere");
            assertThat(message.stopReason()).contains(StopReason.END_TURN);
            assertThat(message.usage().outputTokens()).isEqualTo(7);
            var body = AnthropicTestUtils.body(server.requests().getFirst());
            assertThat(body.path("stream").asBoolean()).isTrue();
        }
    }
}
