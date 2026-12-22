package tungnn.tutor.java.tool.hub.plugin.crawler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.BrowserCrawlService;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class CrawlerToolTest {

    private static final class FakeService implements BrowserCrawlService {
        final AtomicInteger closed = new AtomicInteger();
        final List<String> events = new ArrayList<>();
        int browsers;

        @Override
        public int openBrowsers() {
            events.add("open");
            return browsers;
        }

        @Override
        public WebCrawler.Result crawl(WebCrawler.Request request) {
            return crawlAll(List.of(request)).getFirst();
        }

        @Override
        public List<WebCrawler.Result> crawlAll(List<? extends WebCrawler.Request> requests) {
            events.add("crawl");
            var results = new ArrayList<WebCrawler.Result>();
            for (var request : requests) {
                results.add(
                        request.url().contains("bad")
                                ? new WebCrawler.Result.Failure(request.url(), new IllegalStateException("boom"))
                                : new WebCrawler.Result.Success(
                                        request.url(), "Same title", "body of " + request.url()));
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

    private ToolContext gate(boolean cancel) {
        return new ToolContext() {
            @Override
            public Logger logger() {
                return null;
            }

            @Override
            public Path dataDir() {
                return null;
            }

            @Override
            public void awaitContinue(String message) throws InterruptedException {
                service.events.add("gate");
                if (cancel) {
                    throw new InterruptedException();
                }
            }
        };
    }

    @Test
    void waitsForContinueAfterOpeningTheBrowsers() throws ToolException {
        service.browsers = 1;

        tool.execute(gate(false), Map.of("urls", "https://example.org/a"));

        assertThat(service.events).containsExactly("open", "gate", "crawl");
    }

    @Test
    void doesNotWaitWhenNoWindowIsOpen() throws ToolException {
        tool.execute(gate(false), Map.of("urls", "https://example.org/a"));

        assertThat(service.events).containsExactly("open", "crawl");
    }

    @Test
    void closesTheBrowsersWhenCancelledAtTheGate() {
        service.browsers = 1;

        assertThatThrownBy(() -> tool.execute(gate(true), Map.of("urls", "https://example.org/a")))
                .isInstanceOf(ToolException.class);

        assertThat(Thread.interrupted()).isTrue();
        assertThat(service.events).containsExactly("open", "gate");
        assertThat(service.closed).hasValue(1);
    }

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

    private static ToolFile text(String name, String content) {
        return new ToolFile(name, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> zipNames(ToolFile file) throws IOException {
        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(file.content()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    @Test
    void courseFilesBecomeFolders() throws ToolException, IOException {
        var result = tool.execute(
                null,
                Map.of(
                        "source",
                        "course",
                        "course",
                        List.of(
                                text("course-a.txt", "https://example.org/a1\nhttps://example.org/a2\n"),
                                text("course-b.txt", "# note\nhttps://example.org/b1\n"))));

        assertThat(zipNames((ToolFile) result.data()))
                .containsExactlyInAnyOrder(
                        "course-a/1 - Same_title.md", "course-a/2 - Same_title.md", "course-b/1 - Same_title.md");
    }

    @Test
    void specFolderKeepsTheHierarchyWithoutThePickedFolderName() throws ToolException, IOException {
        var result = tool.execute(
                null,
                Map.of(
                        "source",
                        "spec",
                        "spec",
                        List.of(
                                text("spec/java/basics.txt", "https://example.org/a"),
                                text("spec/top.txt", "https://example.org/b"),
                                text("spec/.DS_Store", "x"),
                                text("spec/readme.md", "ignored"))));

        assertThat(zipNames((ToolFile) result.data()))
                .containsExactlyInAnyOrder("java/basics/1 - Same_title.md", "top/1 - Same_title.md");
    }

    @Test
    void specFilesWithoutRelativePathsAreScannedFlat() throws ToolException, IOException {
        var result =
                tool.execute(null, Map.of("source", "spec", "spec", List.of(text("top.txt", "https://example.org/b"))));

        assertThat(zipNames((ToolFile) result.data())).containsExactly("top/1 - Same_title.md");
    }

    @Test
    void rejectsInvalidCourseAndSpecInput() {
        assertThatThrownBy(() -> tool.execute(null, Map.of("source", "course")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("course file");
        assertThatThrownBy(() -> tool.execute(null, Map.of("source", "spec", "spec", List.of(text("s/../x.txt", "u")))))
                .hasMessageContaining("Invalid file path");
        assertThatThrownBy(() -> tool.execute(
                        null, Map.of("source", "course", "course", List.of(text("empty.txt", "# only a comment")))))
                .hasMessageContaining("no url");
        assertThatThrownBy(() -> tool.execute(
                        null,
                        Map.of(
                                "source",
                                "course",
                                "course",
                                List.of(text("a.txt", "https://x.org"), text("a.md", "https://y.org")))))
                .hasMessageContaining("Duplicate course file");
        assertThatThrownBy(() -> tool.execute(null, Map.of("source", "other"))).hasMessageContaining("Unknown source");
    }
}
