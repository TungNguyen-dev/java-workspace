package tungnn.tutor.java.tool.crawler;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.ai.util.LlmClientUtils;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.core.WebCrawlerRegistry;
import tungnn.tutor.java.tool.crawler.output.CrawlResultWriter;
import tungnn.tutor.java.tool.crawler.output.FileCrawlResultWriter;
import tungnn.tutor.java.tool.crawler.output.ObsidianCrawlResultWriter;
import tungnn.tutor.java.tool.crawler.refine.ContentRefiner;
import tungnn.tutor.java.tool.crawler.refine.LlmTranscriptRefiner;
import tungnn.tutor.java.tool.crawler.service.DefaultWebCrawlService;

public class WebCrawlApp {

    private static final String USAGE =
            "Usage: WebCrawlApp <url>... [--out dir] [--drivers n] [--vault [--folder path] [--template name]]"
                    + " [--llm provider[:model][@effort]]";
    private static final Path DEFAULT_OUT = Path.of("storage", "tool-crawler-core");
    private static final int DEFAULT_DRIVERS = 2;
    private static final String DEFAULT_TEMPLATE = "Technical/Web Clip";

    record Args(List<String> urls, Path out, int drivers, boolean vault, String folder, String template, String llm) {}

    static void main(String[] args) {
        Args parsed;
        ContentRefiner refiner;
        try {
            parsed = parse(args);
            refiner = newRefiner(parsed);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(1);
            return;
        }

        var failed = 0;
        var registry = WebCrawlerRegistry.defaults();
        try (var driverPool =
                        new GenericWebDriverPool(WebDriverPoolConfig.fromEnv().withMaxTotal(parsed.drivers()));
                var service =
                        new DefaultWebCrawlService(driverPool, registry, DefaultWebCrawlService.Options.defaults())) {
            var writer = newWriter(parsed);
            var requests =
                    parsed.urls().stream().map(WebCrawler.Request.PageUrl::new).toList();
            for (var result : service.crawlAll(requests)) {
                switch (result) {
                    case WebCrawler.Result.Success crawled -> {
                        var success = refine(refiner, registry, crawled);
                        try {
                            System.out.println("Saved " + writer.write(success));
                        } catch (RuntimeException e) {
                            failed++;
                            System.err.println("Failed to save " + success.url() + ": " + e.getMessage());
                        }
                    }
                    case WebCrawler.Result.Failure(var url, var exception) -> {
                        failed++;
                        System.err.println("Failed " + url + ": " + exception.getMessage());
                    }
                }
            }
        }
        System.out.println("Done: " + (parsed.urls().size() - failed) + " succeeded, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    static Args parse(String[] args) {
        var urls = new ArrayList<String>();
        var out = DEFAULT_OUT;
        var drivers = DEFAULT_DRIVERS;
        var vault = false;
        var folder = "";
        var template = DEFAULT_TEMPLATE;
        String llm = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--out" -> out = Path.of(value(args, ++i, "--out"));
                case "--drivers" -> drivers = parseDrivers(value(args, ++i, "--drivers"));
                case "--vault" -> vault = true;
                case "--folder" -> folder = value(args, ++i, "--folder");
                case "--template" -> template = value(args, ++i, "--template");
                case "--llm" -> {
                    llm = value(args, ++i, "--llm");
                    LlmSpec.parse(llm);
                }
                default -> {
                    if (args[i].startsWith("--")) {
                        throw new IllegalArgumentException("Unknown option: " + args[i]);
                    }
                    urls.add(args[i]);
                }
            }
        }
        if (urls.isEmpty()) {
            throw new IllegalArgumentException("Missing url");
        }
        return new Args(List.copyOf(urls), out, drivers, vault, folder, template, llm);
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
        return args.llm() == null
                ? null
                : new LlmTranscriptRefiner(LlmClientUtils.create(LlmSpec.parse(args.llm()), System::getenv));
    }

    private static WebCrawler.Result.Success refine(
            ContentRefiner refiner, WebCrawlerRegistry registry, WebCrawler.Result.Success crawled) {
        if (refiner == null
                || registry.resolve(new WebCrawler.Request.PageUrl(crawled.url())).kind()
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
