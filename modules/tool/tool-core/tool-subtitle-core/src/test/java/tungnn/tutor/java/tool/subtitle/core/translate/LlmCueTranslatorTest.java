package tungnn.tutor.java.tool.subtitle.core.translate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.Transcript;

class LlmCueTranslatorTest {

    private final List<String> requests = new ArrayList<>();

    private LlmCueTranslator translator(UnaryOperator<String> replies) {
        ChatModel model = prompt -> {
            var request = prompt.getUserMessage().getText();
            requests.add(request);
            return new ChatResponse(List.of(new Generation(new AssistantMessage(replies.apply(request)))));
        };
        return new LlmCueTranslator(LlmClientUtils.of(model, LlmProvider.CUSTOM_OPENAI));
    }

    private static Transcript transcript(int count) {
        return new Transcript(
                "en",
                IntStream.range(0, count)
                        .mapToObj(i -> new Cue(Duration.ofSeconds(i), Duration.ofSeconds(i + 1), "line " + i))
                        .toList());
    }

    private static String translated(String request) {
        return request.replace("line", "dong");
    }

    @Test
    void translatesInBatchesKeepingTimestamps() {
        var source = transcript(90);

        var result = translator(request -> "```json\n" + translated(request) + "\n```")
                .translate(source, "vi");

        assertThat(requests).hasSize(3);
        assertThat(result.language()).isEqualTo("vi");
        assertThat(result.cues()).hasSize(90);
        assertThat(result.cues())
                .extracting(Cue::start)
                .isEqualTo(source.cues().stream().map(Cue::start).toList());
        assertThat(result.cues())
                .extracting(Cue::end)
                .isEqualTo(source.cues().stream().map(Cue::end).toList());
        assertThat(result.cues().get(89).text()).isEqualTo("dong 89");
    }

    @Test
    void retriesABadReply() {
        var result = translator(request -> requests.size() == 1 ? "sorry" : translated(request))
                .translate(transcript(2), "vi");

        assertThat(requests).hasSize(2);
        assertThat(result.cues()).extracting(Cue::text).containsExactly("dong 0", "dong 1");
    }

    @Test
    void failsOnRepliesThatLoseAddReorderOrBlankLines() {
        var lost = "[{\"id\":1,\"text\":\"a\"}]";
        var added = "[{\"id\":1,\"text\":\"a\"},{\"id\":2,\"text\":\"b\"},{\"id\":3,\"text\":\"c\"}]";
        var reordered = "[{\"id\":2,\"text\":\"b\"},{\"id\":1,\"text\":\"a\"}]";
        var blank = "[{\"id\":1,\"text\":\"a\"},{\"id\":2,\"text\":\" \"}]";
        var holes = "[{\"id\":1,\"text\":\"a\"},null]";

        for (var reply : List.of(lost, added, reordered, blank, holes, "", "null")) {
            requests.clear();
            assertThatThrownBy(() -> translator(request -> reply).translate(transcript(2), "vi"))
                    .as(reply)
                    .isInstanceOf(SubtitleException.class)
                    .hasMessageContaining("cues 1-2 after 3 attempts");
            assertThat(requests).hasSize(3);
        }
    }

    @Test
    void wrapsClientFailures() {
        var translator = translator(request -> {
            throw new IllegalStateException("offline");
        });

        assertThatThrownBy(() -> translator.translate(transcript(1), "vi"))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("offline");
    }
}
