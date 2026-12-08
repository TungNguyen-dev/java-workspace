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
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.pf4j.Extension;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.core.WebCrawlerRegistry;
import tungnn.tutor.java.tool.crawler.course.Course;
import tungnn.tutor.java.tool.crawler.output.CrawlResultWriter;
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
    private static final String PROFILE_PREFIX = "crawler_";
    private static final String MARKDOWN_TYPE = "text/markdown";

    @FunctionalInterface
    interface ServiceFactory {
        BrowserCrawlService create(int drivers, boolean headless);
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
                new ParamSpec("source", "enum:urls|course|spec", true, "Source", "urls", "Which input below is used"),
                new ParamSpec("urls", "text", false, "URLs", null, "One URL per line")
                        .withVisibleWhen("source=urls"),
                new ParamSpec(
                        "course",
                        "files",
                        false,
                        "Course files",
                        null,
                        ".txt files, one URL per line, each file becomes a folder")
                        .withVisibleWhen("source=course"),
                new ParamSpec(
                        "spec",
                        "folder",
                        false,
                        "Spec folder",
                        null,
                        "Folder of course .txt files, subfolders are kept")
                        .withVisibleWhen("source=spec"),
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
        var plan = CrawlInputs.read(sourceOf(in.get("source")), in);
        var drivers = driversOf(in.get("drivers"));
        var headless = Boolean.parseBoolean(String.valueOf(in.get("headless")));
        // Selenium resolves its services through the context class loader, also on the crawl worker threads
        return PluginClassLoaderUtils.withPluginClassLoader(CrawlerTool.class, () -> {
            try (var service = serviceFactory.create(Math.min(drivers, plan.total()), headless)) {
                var opened = service.openBrowsers();
                if (opened > 0) {
                    ctx.awaitContinue(
                            "%d browser(s) open. Log in or prepare them, then press Continue to start crawling."
                                    .formatted(opened));
                }
                return crawl(service, plan);
            } catch (InterruptedException e) {
                // restored only after the browsers are closed
                Thread.currentThread().interrupt();
                throw new ToolException("Cancelled", e);
            }
        });
    }

    private static BrowserCrawlService realService(int drivers, boolean headless) {
        var base = WebDriverPoolConfig.fromEnv().withMaxTotal(drivers);
        // A dedicated profile prefix keeps these browsers apart from other users of the default profiles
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
                pool,
                config.headless());
    }

    private static ToolResult crawl(WebCrawlService service, CrawlInputs.Plan plan) throws IOException {
        var requests = plan.courses().stream()
                .flatMap(course -> course.urls().stream())
                .<WebCrawler.Request>map(WebCrawler.Request.PageUrl::new)
                .toList();
        var results = service.crawlAll(requests);

        var directory = Files.createTempDirectory("web-crawl");
        try {
            var root = new FileCrawlResultWriter(directory);
            var files = new ArrayList<Path>();
            var failures = new ArrayList<String>();
            var offset = 0;
            for (var course : plan.courses()) {
                var writer = plan.flat() ? root : courseWriter(root, course);
                var count = course.urls().size();
                var width = String.valueOf(count).length();
                for (var i = 0; i < count; i++) {
                    switch (results.get(offset + i)) {
                        case WebCrawler.Result.Success success -> {
                            // The index keeps pages with the same or an empty title from overwriting each other
                            var prefix = plan.flat() && count == 1 ? "" : ("%0" + width + "d - ").formatted(i + 1);
                            files.add(Path.of(writer.write(success, prefix)));
                        }
                        case WebCrawler.Result.Failure failure ->
                            failures.add(failure.url() + " (" + failure.exception().getMessage() + ")");
                    }
                }
                offset += count;
            }
            return toResult(directory, files, failures, plan);
        } finally {
            deleteRecursively(directory);
        }
    }

    private static CrawlResultWriter courseWriter(CrawlResultWriter writer, Course course) {
        var target = writer;
        for (var folder : course.folders()) {
            target = target.inFolder(folder);
        }
        return target.inFolder(course.name());
    }

    private static ToolResult toResult(Path root, List<Path> files, List<String> failures, CrawlInputs.Plan plan)
            throws IOException {
        var total = plan.total();
        if (files.isEmpty()) {
            return ToolResult.fail("No page could be crawled. Failed: " + String.join("; ", failures));
        }
        ToolFile file;
        if (plan.flat() && files.size() == 1 && total == 1) {
            file = new ToolFile(files.getFirst().getFileName().toString(), MARKDOWN_TYPE, Files.readAllBytes(files.getFirst()));
        } else {
            var name = "crawl-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".zip";
            file = new ToolFile(name, "application/zip", zip(root, files));
        }
        var message = "Crawled %d of %d pages".formatted(files.size(), total);
        if (failures.isEmpty()) {
            return new ToolResult(true, file, message);
        }
        return ToolResult.incomplete(file, message + ". Failed: " + String.join("; ", failures));
    }

    private static byte[] zip(Path root, List<Path> files) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            for (var path : files) {
                out.putNextEntry(new ZipEntry(root.relativize(path).toString().replace('\\', '/')));
                out.write(Files.readAllBytes(path));
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static String sourceOf(Object raw) {
        return raw == null || raw.toString().isBlank() ? "urls" : raw.toString().strip();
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

    static void deleteRecursively(Path directory) {
        try (var paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // A leftover temp folder is harmless
        }
    }
}
