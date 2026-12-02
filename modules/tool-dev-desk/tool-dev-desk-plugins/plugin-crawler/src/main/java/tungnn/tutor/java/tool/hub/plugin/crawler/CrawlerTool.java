package tungnn.tutor.java.tool.hub.plugin.crawler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.pf4j.Extension;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.core.WebCrawlerRegistry;
import tungnn.tutor.java.tool.crawler.output.FileCrawlResultWriter;
import tungnn.tutor.java.tool.crawler.service.DefaultWebCrawlService;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class CrawlerTool implements ToolExtension {

    private static final int MIN_DRIVERS = 1;
    private static final int MAX_DRIVERS = 4;
    private static final int DEFAULT_DRIVERS = 2;
    private static final int MAX_URLS = 100;
    private static final String PROFILE_PREFIX = "crawler_";
    private static final String MARKDOWN_TYPE = "text/markdown";

    @FunctionalInterface
    interface ServiceFactory {
        WebCrawlService create(int drivers, boolean headless);
    }

    private final ServiceFactory serviceFactory;

    public CrawlerTool() {
        this(CrawlerTool::realService);
    }

    CrawlerTool(ServiceFactory serviceFactory) {
        this.serviceFactory = serviceFactory;
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "web-crawl", "Web Crawler", "Crawl web pages into Markdown files", "web", ToolLayout.FORM);
    }

    @Override
    public List<ParamSpec> params() {
        return List.of(
                new ParamSpec("urls", "text", true, "URLs", null, "One URL per line"),
                new ParamSpec(
                        "drivers",
                        "number",
                        false,
                        "Number of browsers",
                        String.valueOf(DEFAULT_DRIVERS),
                        "Between %d and %d".formatted(MIN_DRIVERS, MAX_DRIVERS)),
                new ParamSpec("headless", "boolean", false, "Headless", "false", "Run the browsers without windows"));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        var urls = urlsOf(in.get("urls"));
        var drivers = driversOf(in.get("drivers"));
        var headless = Boolean.parseBoolean(String.valueOf(in.get("headless")));
        // Selenium resolves its services through the context class loader, also on the crawl worker threads
        return PluginClassLoaderUtils.withPluginClassLoader(CrawlerTool.class, () -> {
            try (var service = serviceFactory.create(Math.min(drivers, urls.size()), headless)) {
                return crawl(service, urls);
            }
        });
    }

    private static WebCrawlService realService(int drivers, boolean headless) {
        var base = WebDriverPoolConfig.fromEnv().withMaxTotal(drivers);
        // A dedicated profile prefix keeps these browsers apart from the ones the browser-setup plugin holds
        var config = new WebDriverPoolConfig(
                base.maxTotal(),
                base.maxIdle(),
                base.minIdle(),
                base.maxWait(),
                base.testOnBorrow(),
                PROFILE_PREFIX,
                headless || base.headless());
        var pool = new GenericWebDriverPool(config);
        return new PooledWebCrawlService(
                new DefaultWebCrawlService(pool, WebCrawlerRegistry.defaults(), DefaultWebCrawlService.Options.defaults()),
                pool);
    }

    private static ToolResult crawl(WebCrawlService service, List<String> urls) throws IOException {
        var requests = urls.stream().<WebCrawler.Request>map(WebCrawler.Request.PageUrl::new).toList();
        var results = service.crawlAll(requests);

        var directory = Files.createTempDirectory("web-crawl");
        try {
            var writer = new FileCrawlResultWriter(directory);
            var width = String.valueOf(urls.size()).length();
            var files = new ArrayList<Path>();
            var failures = new ArrayList<String>();
            for (var i = 0; i < results.size(); i++) {
                switch (results.get(i)) {
                    case WebCrawler.Result.Success success -> {
                        // The index keeps pages with the same or an empty title from overwriting each other
                        var prefix = urls.size() == 1 ? "" : ("%0" + width + "d - ").formatted(i + 1);
                        files.add(Path.of(writer.write(success, prefix)));
                    }
                    case WebCrawler.Result.Failure failure ->
                        failures.add(failure.url() + " (" + failure.exception().getMessage() + ")");
                }
            }
            return toResult(files, failures, urls.size());
        } finally {
            deleteRecursively(directory);
        }
    }

    private static ToolResult toResult(List<Path> files, List<String> failures, int total) throws IOException {
        if (files.isEmpty()) {
            return ToolResult.fail("No page could be crawled. Failed: " + String.join("; ", failures));
        }
        ToolFile file;
        if (files.size() == 1 && total == 1) {
            file = new ToolFile(files.getFirst().getFileName().toString(), MARKDOWN_TYPE, Files.readAllBytes(files.getFirst()));
        } else {
            var name = "crawl-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".zip";
            file = new ToolFile(name, "application/zip", zip(files));
        }
        var message = "Crawled %d of %d pages".formatted(files.size(), total);
        if (failures.isEmpty()) {
            return new ToolResult(true, file, message);
        }
        return ToolResult.incomplete(file, message + ". Failed: " + String.join("; ", failures));
    }

    private static byte[] zip(List<Path> files) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            for (var path : files) {
                out.putNextEntry(new ZipEntry(path.getFileName().toString()));
                out.write(Files.readAllBytes(path));
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static List<String> urlsOf(Object raw) throws ToolException {
        if (raw == null || raw.toString().isBlank()) {
            throw new ToolException("Please provide at least one URL.");
        }
        var urls = new LinkedHashSet<String>();
        for (var token : raw.toString().strip().split("\\s+")) {
            var lower = token.toLowerCase(Locale.ROOT);
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                throw new ToolException("Invalid URL: " + token);
            }
            urls.add(token);
        }
        if (urls.size() > MAX_URLS) {
            throw new ToolException("Too many URLs: " + urls.size() + " (maximum " + MAX_URLS + ")");
        }
        return List.copyOf(urls);
    }

    private static int driversOf(Object raw) throws ToolException {
        if (raw == null || raw.toString().isBlank()) {
            return DEFAULT_DRIVERS;
        }
        int drivers;
        try {
            drivers = raw instanceof Number n ? n.intValue() : (int) Double.parseDouble(raw.toString().strip());
        } catch (NumberFormatException e) {
            throw new ToolException("Number of browsers must be a number: " + raw, e);
        }
        if (drivers < MIN_DRIVERS || drivers > MAX_DRIVERS) {
            throw new ToolException("Number of browsers must be between %d and %d".formatted(MIN_DRIVERS, MAX_DRIVERS));
        }
        return drivers;
    }

    private static void deleteRecursively(Path directory) {
        try (var paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // A leftover temp folder is harmless
        }
    }
}
