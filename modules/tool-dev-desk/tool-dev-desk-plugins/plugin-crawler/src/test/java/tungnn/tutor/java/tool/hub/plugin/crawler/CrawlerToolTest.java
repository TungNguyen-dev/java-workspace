package tungnn.tutor.java.tool.hub.plugin.crawler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class CrawlerToolTest {

    private static final class FakeService implements WebCrawlService {
        final AtomicInteger closed = new AtomicInteger();

        @Override
        public WebCrawler.Result crawl(WebCrawler.Request request) {
            return crawlAll(List.of(request)).getFirst();
        }

        @Override
        public List<WebCrawler.Result> crawlAll(List<? extends WebCrawler.Request> requests) {
            var results = new ArrayList<WebCrawler.Result>();
            for (var request : requests) {
                results.add(
                        request.url().contains("bad")
                                ? new WebCrawler.Result.Failure(request.url(), new IllegalStateException("boom"))
                                : new WebCrawler.Result.Success(request.url(), "Same title", "body of " + request.url()));
            }
            return results;
        }

        @Override
        public void close() {
            closed.incrementAndGet();
        }
    }

    private final FakeService service = new FakeService();
    private final CrawlerTool tool = new CrawlerTool((drivers, headless) -> service);

    @Test
    void singlePageIsReturnedAsMarkdown() throws ToolException {
        var result = tool.execute(null, Map.of("urls", "https://example.org/a"));

        var file = (ToolFile) result.data();
        assertThat(file.filename()).isEqualTo("Same_title.md");
        assertThat(new String(file.content(), StandardCharsets.UTF_8)).contains("body of https://example.org/a");
        assertThat(service.closed).hasValue(1);
    }

    @Test
    void severalPagesWithTheSameTitleAreZippedWithoutOverwriting() throws ToolException, IOException {
        var result = tool.execute(
                null, Map.of("urls", "https://example.org/a\nhttps://example.org/b\nhttps://example.org/bad"));

        assertThat(result.incomplete()).isTrue();
        assertThat(result.message()).contains("Crawled 2 of 3", "https://example.org/bad (boom)");
        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(((ToolFile) result.data()).content()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        assertThat(names).containsExactly("1 - Same_title.md", "2 - Same_title.md");
    }

    @Test
    void failsWhenNothingWasCrawled() throws ToolException {
        var result = tool.execute(null, Map.of("urls", "https://example.org/bad"));

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("No page could be crawled");
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> tool.execute(null, Map.of())).isInstanceOf(ToolException.class);
        assertThatThrownBy(() -> tool.execute(null, Map.of("urls", "ftp://x"))).hasMessageContaining("Invalid URL");
        assertThatThrownBy(() -> tool.execute(null, Map.of("urls", "https://a.org", "drivers", 9)))
                .hasMessageContaining("between 1 and 4");
    }
}
