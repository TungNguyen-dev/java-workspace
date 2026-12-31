package tungnn.tutor.java.sample.anthropic.messages;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.MessageParam;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;

class MultiTurnSampleTest {

    @Test
    void replaysEarlierTurnsWithThinkingBlocks() {
        try (var stub = StubServer.start(request -> StubServer.Reply.ok(FixtureUtils.read("message.json")))) {
            var client = AnthropicTestUtils.client(stub.baseUrl());
            var history = new ArrayList<MessageParam>();

            MultiTurnSample.send(client, history, "first");
            MultiTurnSample.send(client, history, "second");

            assertThat(history).hasSize(4);
            var messages = AnthropicTestUtils.body(stub.requests().getLast()).path("messages");
            assertThat(messages).hasSize(3);
            assertThat(messages.path(1).path("role").asText()).isEqualTo("assistant");
            assertThat(messages.path(1)
                            .path("content")
                            .path(0)
                            .path("signature")
                            .asText())
                    .isEqualTo("sig-1");
            assertThat(messages.path(2).path("content").asText()).isEqualTo("second");
        }
    }
}
