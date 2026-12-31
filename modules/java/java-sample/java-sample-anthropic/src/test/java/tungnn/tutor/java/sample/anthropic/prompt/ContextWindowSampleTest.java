package tungnn.tutor.java.sample.anthropic.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.ThinkingBlockParam;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.sample.anthropic.AnthropicTestUtils;
import tungnn.tutor.java.sample.anthropic.ScriptedServer;
import tungnn.tutor.java.testing.FixtureUtils;

class ContextWindowSampleTest {

    @Test
    void startsOverFromASummaryWhenOverBudget() {
        var replies = new ArrayList<>(
                List.of("prompt/answer.json", "prompt/token-count.json", "prompt/summary.json", "prompt/answer.json"));
        try (var server =
                ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(replies.removeFirst())))) {
            var client = AnthropicTestUtils.client(server.baseUrl());
            var history = new ArrayList<MessageParam>();

            ContextWindowSample.ask(client, history, "first", 1000);
            ContextWindowSample.ask(client, history, "second", 1000);

            var summaryRequest = AnthropicTestUtils.body(server.requests().get(2));
            assertThat(summaryRequest.path("system").asText()).isEqualTo(ContextWindowSample.SYSTEM);
            assertThat(summaryRequest
                            .path("messages")
                            .path(1)
                            .path("content")
                            .path(0)
                            .path("signature")
                            .asText())
                    .isEqualTo("sig-1");
            var last = AnthropicTestUtils.body(server.requests().getLast()).path("messages");
            assertThat(last).hasSize(1);
            assertThat(last.path(0).path("content").asText()).contains("<summary>", "Release is on Friday.", "second");
            assertThat(history).hasSize(2);
        }
    }

    @Test
    void keepsHistoryWhenTheSummaryIsCutOff() {
        var replies =
                new ArrayList<>(List.of("prompt/answer.json", "prompt/token-count.json", "prompt/truncated.json"));
        try (var server =
                ScriptedServer.start(request -> ScriptedServer.Reply.json(FixtureUtils.read(replies.removeFirst())))) {
            var client = AnthropicTestUtils.client(server.baseUrl());
            var history = new ArrayList<MessageParam>();
            ContextWindowSample.ask(client, history, "first", 1000);
            var before = List.copyOf(history);

            assertThatThrownBy(() -> ContextWindowSample.ask(client, history, "second", 1000))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(history).isEqualTo(before);
        }
    }

    @Test
    void trimDropsOldExchangesAndTheKeptThinking() {
        var assistant = MessageParam.ofAssistantOfContentBlockParams(List.of(
                ContentBlockParam.ofThinking(ThinkingBlockParam.builder()
                        .thinking("")
                        .signature("sig-1")
                        .build()),
                ContentBlockParam.ofText(TextBlockParam.builder().text("answer").build())));
        var history = List.of(MessageParam.ofUser("one"), assistant, MessageParam.ofUser("two"), assistant);

        var trimmed = ContextWindowSample.trim(history, 1);

        assertThat(trimmed).hasSize(2);
        assertThat(trimmed.getLast().asAssistant().content().asContentBlockParams())
                .noneMatch(ContentBlockParam::isThinking);
        assertThat(ContextWindowSample.trim(history, 2)).isEqualTo(history);
    }
}
