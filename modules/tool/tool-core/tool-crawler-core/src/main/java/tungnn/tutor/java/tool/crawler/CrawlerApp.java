package tungnn.tutor.java.tool.crawler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.selenium.pool.WebDriverPoolUtils;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.core.WebCrawlerRegistry;
import tungnn.tutor.java.tool.crawler.course.Course;
import tungnn.tutor.java.tool.crawler.course.CourseFileUtils;
import tungnn.tutor.java.tool.crawler.output.CrawlResultWriter;
import tungnn.tutor.java.tool.crawler.output.FileCrawlResultWriter;
import tungnn.tutor.java.tool.crawler.output.ObsidianCrawlResultWriter;
import tungnn.tutor.java.tool.crawler.refine.ContentRefiner;
import tungnn.tutor.java.tool.crawler.refine.LlmTranscriptRefiner;
import tungnn.tutor.java.tool.crawler.service.DefaultWebCrawlService;

public class CrawlerApp {

    private static final String USAGE =
            "Usage: CrawlerApp [<url>...] [--course file]... [--spec dir]... [--out dir] [--drivers n] [--vault"
                    + " [--folder path] [--template name]] [--provider p --model m [--effort e] [--temperature t]]";
    private static final Path DEFAULT_OUT = Path.of("storage", "tool-crawler-core");
    private static final int DEFAULT_DRIVERS = 2;
    private static final String DEFAULT_TEMPLATE = "Technical/Web Clip";

    record Args(
            List<String> urls,
            List<Path> courses,
            List<Path> specs,
            Path out,
            int drivers,
            boolean vault,
            String folder,
            String template,
            LlmSettings llm) {}

    static void main(String[] args) {
        Args parsed;
        ContentRefiner refiner;
        List<Course> courses;
        try {
            parsed = parse(args);
            courses = Stream.concat(
                            parsed.courses().stream().map(CourseFileUtils::read),
                            parsed.specs().stream().flatMap(spec -> CourseFileUtils.scan(spec).stream()))
                    .toList();
            refiner = newRefiner(parsed);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(1);
            return;
        }

        var failed = 0;
        var total = 0;
        var registry = WebCrawlerRegistry.defaults();
        var requests = new ArrayList<WebCrawler.Request>();
        parsed.urls().forEach(url -> requests.add(new WebCrawler.Request.PageUrl(url)));
        courses.forEach(course -> course.urls().forEach(url -> requests.add(new WebCrawler.Request.PageUrl(url))));
        total = requests.size();
        var config = WebDriverPoolConfig.fromEnv().withMaxTotal(Math.max(1, Math.min(parsed.drivers(), total)));
        try (var driverPool = new GenericWebDriverPool(config);
                var service =
                        new DefaultWebCrawlService(driverPool, registry, DefaultWebCrawlService.Options.defaults())) {
            var writer = newWriter(parsed);
            if (!config.headless() && total > 0) {
                WebDriverPoolUtils.openBrowsers(driverPool, driverPool.size());
                awaitEnter();
            }

            var results = service.crawlAll(requests);
            var offset = 0;
            for (var result : results.subList(0, parsed.urls().size())) {
                failed += save(writer, "", refiner, registry, result) ? 0 : 1;
            }
            offset += parsed.urls().size();
            for (var course : courses) {
                var courseWriter = courseWriter(writer, course);
                var width = String.valueOf(course.urls().size()).length();
                for (var i = 0; i < course.urls().size(); i++) {
                    var prefix = ("%0" + width + "d - ").formatted(i + 1);
                    failed += save(courseWriter, prefix, refiner, registry, results.get(offset + i)) ? 0 : 1;
                }
                offset += course.urls().size();
            }
        }
        System.out.println("Done: " + (total - failed) + " succeeded, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void awaitEnter() {
        System.out.println("Browsers are open. Log in or prepare them, then press Enter to start crawling.");
        try {
            // end of input also continues, so a script without a terminal does not hang
            new BufferedReader(new InputStreamReader(System.in)).readLine();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read from standard input", e);
        }
    }

    private static CrawlResultWriter courseWriter(CrawlResultWriter writer, Course course) {
        var target = writer;
        for (var folder : course.folders()) {
            target = target.inFolder(folder);
        }
        return target.inFolder(course.name());
    }

    private static boolean save(
            CrawlResultWriter writer,
            String prefix,
            ContentRefiner refiner,
            WebCrawlerRegistry registry,
            WebCrawler.Result result) {
        switch (result) {
            case WebCrawler.Result.Success crawled -> {
                var success = refine(refiner, registry, crawled);
                try {
                    System.out.println("Saved " + writer.write(success, prefix));
                    return true;
                } catch (RuntimeException e) {
                    System.err.println("Failed to save " + success.url() + ": " + e.getMessage());
                    return false;
                }
            }
            case WebCrawler.Result.Failure(var url, var exception) -> {
                System.err.println("Failed " + url + ": " + exception.getMessage());
                return false;
            }
        }
    }

    static Args parse(String[] args) {
        var urls = new ArrayList<String>();
        var courses = new ArrayList<Path>();
        var specs = new ArrayList<Path>();
        var out = DEFAULT_OUT;
        var drivers = DEFAULT_DRIVERS;
        var vault = false;
        var folder = "";
        var template = DEFAULT_TEMPLATE;
        var llm = LlmOptions.NONE;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--course" -> courses.add(Path.of(value(args, ++i, "--course")));
                case "--spec" -> specs.add(Path.of(value(args, ++i, "--spec")));
                case "--out" -> out = Path.of(value(args, ++i, "--out"));
                case "--drivers" -> drivers = parseDrivers(value(args, ++i, "--drivers"));
                case "--vault" -> vault = true;
                case "--folder" -> folder = value(args, ++i, "--folder");
                case "--template" -> template = value(args, ++i, "--template");
                case "--provider", "--model", "--effort", "--temperature" -> {
                    llm = llm.withOption(args[i], value(args, i + 1, args[i]));
                    i++;
                }
                default -> {
                    if (args[i].startsWith("--")) {
                        throw new IllegalArgumentException("Unknown option: " + args[i]);
                    }
                    urls.add(args[i]);
                }
            }
        }
        if (urls.isEmpty() && courses.isEmpty() && specs.isEmpty()) {
            throw new IllegalArgumentException("Missing url, --course or --spec");
        }
        return new Args(
                List.copyOf(urls),
                List.copyOf(courses),
                List.copyOf(specs),
                out,
                drivers,
                vault,
                folder,
                template,
                llm.settings());
    }

    private static String value(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + option);
        }
        return args[index];
    }

    private static int parseDrivers(String text) {
        try {
            var drivers = Integer.parseInt(text);
            if (drivers > 0) {
                return drivers;
            }
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException("--drivers must be a positive number: " + text);
    }

    private static ContentRefiner newRefiner(Args args) {
        return args.llm() == null ? null : new LlmTranscriptRefiner(LlmClientUtils.create(args.llm(), System::getenv));
    }

    private static WebCrawler.Result.Success refine(
            ContentRefiner refiner, WebCrawlerRegistry registry, WebCrawler.Result.Success crawled) {
        if (refiner == null
                || registry.resolve(new WebCrawler.Request.PageUrl(crawled.url()))
                                .kind()
                        != WebCrawlerRegistry.ContentKind.TRANSCRIPT) {
            return crawled;
        }
        try {
            return refiner.refine(crawled);
        } catch (RuntimeException e) {
            System.err.println("Refine failed for " + crawled.url() + ", saving raw transcript: " + e.getMessage());
            return crawled;
        }
    }

    private static CrawlResultWriter newWriter(Args args) {
        return args.vault()
                ? ObsidianCrawlResultWriter.fromEnv(args.folder(), args.template())
                : new FileCrawlResultWriter(args.out());
    }
}
