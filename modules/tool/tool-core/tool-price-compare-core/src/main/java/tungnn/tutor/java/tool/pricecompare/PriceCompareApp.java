package tungnn.tutor.java.tool.pricecompare;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolUtils;
import tungnn.tutor.java.tool.crawler.service.DefaultWebCrawlService;
import tungnn.tutor.java.tool.pricecompare.config.PriceCompareConfig;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PriceCrawlerRegistry;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;
import tungnn.tutor.java.tool.pricecompare.report.CsvReportWriter;
import tungnn.tutor.java.tool.pricecompare.report.MarkdownReportWriter;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public final class PriceCompareApp {

    private static final String USAGE =
            "Usage: PriceCompareApp <product name>... [--input file] [--sources a,b] [--top n] [--out dir] [--provider"
                    + " p] [--model m] [--effort e] [--temperature t] [--config file] [--drivers n] [--headless]";
    private static final String MODEL_ENV = "PRICE_COMPARE_LLM";
    private static final Path DEFAULT_OUT = Path.of("storage", "tool-price-compare-core");
    private static final int DEFAULT_DRIVERS = 2;
    private static final ArgsSpec SPEC = ArgsSpec.builder()
            .value("input", "sources", "top", "out", "config", "drivers")
            .value(LlmOptions.FIELDS)
            .flag("headless")
            .build();

    record Args(
            List<String> products,
            Path input,
            List<String> sources,
            Integer top,
            Path out,
            LlmOptions llm,
            Path config,
            int drivers,
            boolean headless) {}

    private PriceCompareApp() {}

    static void main(String[] args) {
        try {
            run(parse(args));
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(1);
        }
    }

    static Args parse(String[] args) {
        var parsed = ArgsUtils.parse(args, SPEC);
        var products = new ArrayList<>(parsed.positionals());
        var input = parsed.has("input") ? Path.of(parsed.value("input")) : null;
        var sources = parsed.list("sources");
        var top = parsed.has("top") ? Integer.valueOf(Integer.parseInt(parsed.value("top"))) : null;
        var out = parsed.has("out") ? Path.of(parsed.value("out")) : DEFAULT_OUT;
        var llm = LlmOptions.from(parsed);
        var config = parsed.has("config") ? Path.of(parsed.value("config")) : null;
        var drivers = parsed.has("drivers") ? Integer.parseInt(parsed.value("drivers")) : DEFAULT_DRIVERS;
        var headless = parsed.flag("headless");
        if (input != null) {
            try {
                Files.readAllLines(input).stream()
                        .map(String::strip)
                        .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                        .forEach(products::add);
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read " + input, e);
            }
        }
        if (products.isEmpty()) {
            throw new IllegalArgumentException("At least one product name is required");
        }
        return new Args(List.copyOf(products), input, sources, top, out, llm, config, drivers, headless);
    }

    private static void run(Args args) {
        var config = args.config() != null
                ? PriceCompareConfig.load(args.config())
                : PriceCompareConfig.fromEnv(System::getenv);
        var sources = PriceCompareAssembler.selectSources(config, args.sources());
        config = config.withSources(sources);
        if (args.top() != null) {
            config = config.withTop(args.top());
        }
        var settings = args.llm().settings(LlmSettings.fromEnv(System::getenv, MODEL_ENV));
        if (settings == null) {
            throw new IllegalArgumentException("A model is required: use --provider and --model or set "
                    + MODEL_ENV
                    + "_PROVIDER and "
                    + MODEL_ENV
                    + "_MODEL");
        }
        var llm = LlmClientUtils.create(settings, System::getenv);

        var pool = PriceCompareAssembler.poolConfig(sources, args.drivers(), args.headless());
        var results = new ArrayList<PriceCompareResult>();
        try (var driverPool = new GenericWebDriverPool(pool);
                var crawler = new DefaultWebCrawlService(
                        driverPool, PriceCrawlerRegistry.create(sources), DefaultWebCrawlService.Options.defaults())) {
            if (!pool.headless() && sources.stream().anyMatch(SearchSource::antiBot)) {
                WebDriverPoolUtils.openBrowsers(driverPool, driverPool.size());
                awaitEnter();
            }
            var service = PriceCompareAssembler.service(crawler, llm, config, Clock.systemDefaultZone());
            for (var product : args.products()) {
                results.add(service.compare(product));
            }
        }
        write(args.out(), results);
    }

    private static void write(Path out, List<PriceCompareResult> results) {
        try {
            Files.createDirectories(out);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + out, e);
        }
        var markdown = out.resolve("report.md");
        try {
            Files.writeString(markdown, MarkdownReportWriter.write(results));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + markdown, e);
        }
        CsvReportWriter.write(out.resolve("report.csv"), results);
        var offers = results.stream().mapToInt(r -> r.offers().size()).sum();
        var failures = results.stream().mapToInt(r -> r.failures().size()).sum();
        System.out.println("Done: " + offers + " offer(s), " + failures + " issue(s). Report: " + markdown);
        if (offers == 0) {
            System.exit(1);
        }
    }

    private static void awaitEnter() {
        System.out.println("Browsers are open. Log in to Shopee/Lazada if needed, then press Enter to start.");
        try {
            // end of input also continues, so a script without a terminal does not hang
            new BufferedReader(new InputStreamReader(System.in)).readLine();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read from standard input", e);
        }
    }
}
