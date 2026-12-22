package tungnn.tutor.java.tool.crawler.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

class LlmTranscriptRefinerTest {

    @Test
    void refinesShortContentInOneCallAndKeepsUrlAndTitle() {
        var client = mock(LlmClient.class);
        when(client.chat(anyString(), anyString())).thenReturn("```markdown\nHello there.\n```");

        var result = new LlmTranscriptRefiner(client).refine(new WebCrawler.Result.Success("u", "T", "hello uh there"));

        assertThat(result).isEqualTo(new WebCrawler.Result.Success("u", "T", "Hello there."));
        var user = ArgumentCaptor.forClass(String.class);
        verify(client).chat(anyString(), user.capture());
        assertThat(user.getValue()).startsWith("Part 1 of 1").endsWith("hello uh there");
    }

    @Test
    void splitsLongContentAtWhitespaceAndKeepsOrder() {
        var words = "word "
                .repeat(LlmTranscriptRefiner.MAX_CHUNK_CHARS / 5 * 2 + 10)
                .strip();
        var client = mock(LlmClient.class);
        when(client.chat(anyString(), anyString())).thenReturn("a", "b", "c");

        var result = new LlmTranscriptRefiner(client).refine(new WebCrawler.Result.Success("u", "T", words));

        var user = ArgumentCaptor.forClass(String.class);
        verify(client, times(3)).chat(anyString(), user.capture());
        assertThat(user.getAllValues().get(0)).startsWith("Part 1 of 3");
        assertThat(user.getAllValues().get(2)).startsWith("Part 3 of 3");
        assertThat(result.content()).isEqualTo("a\n\nb\n\nc");
        assertThat(LlmTranscriptRefiner.split(words))
                .allSatisfy(chunk -> assertThat(chunk)
                        .hasSizeLessThanOrEqualTo(LlmTranscriptRefiner.MAX_CHUNK_CHARS)
                        .startsWith("word")
                        .endsWith("word"));
    }

    @Test
    void wrapsClientFailure() {
        var client = mock(LlmClient.class);
        when(client.chat(anyString(), anyString())).thenThrow(new IllegalStateException("boom"));

        assertThatThrownBy(() -> new LlmTranscriptRefiner(client).refine(new WebCrawler.Result.Success("u", "T", "x")))
                .isInstanceOf(ContentRefineException.class)
                .hasMessageContaining("part 1 of 1")
                .hasMessageContaining("boom");
    }
}
