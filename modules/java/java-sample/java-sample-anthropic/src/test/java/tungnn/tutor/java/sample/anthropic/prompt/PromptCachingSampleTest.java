package tungnn.tutor.java.sample.anthropic.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.MessageParam;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class PromptCachingSampleTest {

    @Test
    void marksStablePrefixAndReadsItOnTheNextTurn() {
        var replies = new ArrayList<>(List.of("prompt/cache-write.json", "prompt/cache-read.json"));
        try (var server =
                ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(replies.removeFirst())))) {
            var client = AnthropicTestUtils.client(server.baseUrl());
            var history = new ArrayList<MessageParam>();

            var first = PromptCachingSample.ask(client, "manual", history, "first");
            var second = PromptCachingSample.ask(client, "manual", history, "second");

            assertThat(PromptCachingSample.outcome(first.usage())).isEqualTo(PromptCachingSample.CacheOutcome.WRITTEN);
            assertThat(PromptCachingSample.outcome(second.usage())).isEqualTo(PromptCachingSample.CacheOutcome.READ);
            var one = AnthropicTestUtils.body(server.requests().getFirst());
            var two = AnthropicTestUtils.body(server.requests().getLast());
            assertThat(two.path("system")).isEqualTo(one.path("system"));
            assertThat(two.path("system")
                            .path(0)
                            .path("cache_control")
                            .path("type")
                            .asText())
                    .isEqualTo("ephemeral");
            assertThat(two.path("cache_control").path("type").asText()).isEqualTo("ephemeral");
            assertThat(two.path("messages").path(0))
                    .isEqualTo(one.path("messages").path(0));
            assertThat(two.path("messages")).hasSize(3);
        }
    }
}
