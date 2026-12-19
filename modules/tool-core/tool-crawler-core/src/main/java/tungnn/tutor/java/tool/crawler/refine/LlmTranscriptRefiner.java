package tungnn.tutor.java.tool.crawler.refine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.ai.chat.LlmOutputUtils;
import tungnn.tutor.java.core.lib.io.resource.ResourceUtils;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

public class LlmTranscriptRefiner implements ContentRefiner {

    static final int MAX_CHUNK_CHARS = 12_000;

    private static final String SYSTEM_PROMPT = ResourceUtils.getResourceAsString("prompts/transcript-refine.md");

    private final LlmClient client;

    public LlmTranscriptRefiner(LlmClient client) {
        this.client = Objects.requireNonNull(client, "client must not be null");
    }

    @Override
    public WebCrawler.Result.Success refine(WebCrawler.Result.Success success) {
        var chunks = split(success.content());
        var refined = new ArrayList<String>(chunks.size());
        for (var i = 0; i < chunks.size(); i++) {
            var user = "Part %d of %d%n%n%s".formatted(i + 1, chunks.size(), chunks.get(i));
            try {
                refined.add(LlmOutputUtils.clean(client.chat(SYSTEM_PROMPT, user)));
            } catch (RuntimeException e) {
                throw new ContentRefineException(
                        "LLM failed on part %d of %d: %s".formatted(i + 1, chunks.size(), e.getMessage()), e);
            }
        }
        return new WebCrawler.Result.Success(success.url(), success.title(), String.join("\n\n", refined));
    }

    static List<String> split(String content) {
        var text = content.strip();
        var chunks = new ArrayList<String>();
        var start = 0;
        while (start < text.length()) {
            var end = Math.min(start + MAX_CHUNK_CHARS, text.length());
            if (end < text.length()) {
                // Transcripts may have no punctuation, so the cut falls on the last whitespace before the limit
                var cut = lastWhitespace(text, start, end);
                end = cut > start ? cut : end;
            }
            chunks.add(text.substring(start, end).strip());
            start = end;
        }
        return chunks.isEmpty() ? List.of("") : chunks;
    }

    private static int lastWhitespace(String text, int start, int end) {
        for (var i = end; i > start; i--) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }
}
