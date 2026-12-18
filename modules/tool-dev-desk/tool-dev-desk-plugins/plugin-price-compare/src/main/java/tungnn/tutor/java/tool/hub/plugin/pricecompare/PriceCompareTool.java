package tungnn.tutor.java.tool.hub.plugin.pricecompare;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.pf4j.Extension;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmEnvConfig;
import tungnn.tutor.java.ai.config.LlmModel;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.hub.api.Experimental;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.pricecompare.PriceCompareAssembler;
import tungnn.tutor.java.tool.pricecompare.config.PriceCompareConfig;
import tungnn.tutor.java.tool.pricecompare.report.CsvReportWriter;
import tungnn.tutor.java.tool.pricecompare.report.MarkdownReportWriter;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

@Experimental
@Extension
public class PriceCompareTool implements ToolExtension {

    private static final String ENV_DEFAULT_MODEL = "DEV_DESK_DEFAULT_MODEL";
    private static final List<String> NO_IGNORED_ENV = List.of();
    private static final int MIN_TOP = 1;
    private static final int MAX_TOP = 10;
    private static final int MAX_PRODUCTS = 20;
    private static final int DRIVERS = 2;

    @FunctionalInterface
    interface SessionFactory {
        PriceCompareSession create(PriceCompareConfig config, LlmClient llm, int drivers, boolean headless);
    }

    private final SessionFactory sessionFactory;
    private final BiFunction<LlmSpec, UnaryOperator<String>, LlmClient> llmFactory;
    private volatile LlmEnvConfig config;

    public PriceCompareTool() {
        this(RealPriceCompareSession::new, LlmClientUtils::create);
    }

    PriceCompareTool(SessionFactory sessionFactory, BiFunction<LlmSpec, UnaryOperator<String>, LlmClient> llmFactory) {
        this.sessionFactory = sessionFactory;
        this.llmFactory = llmFactory;
    }

    @Override
    public void init(ToolContext ctx) {
        if (ctx != null && ctx.dataDir() != null) {
            var dir = ctx.dataDir().toAbsolutePath();
            // The parent is the hub data root, so one llm.properties there serves every plugin
            config = LlmEnvConfig.of(dir, dir.getParent());
        }
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "price-compare",
                "Price Compare",
                "Find a product by name on several shops, crawl its prices and compute the final price after discounts",
                "web",
                ToolLayout.FORM);
    }

    @Override
    public List<ParamSpec> params() {
        return List.of(
                new ParamSpec("products", "text", true, "Products", null, "One product name per line"),
                new ParamSpec(
                        "top",
                        "number",
                        false,
                        "Links per shop",
                        String.valueOf(PriceCompareConfig.DEFAULT_TOP),
                        "Between %d and %d".formatted(MIN_TOP, MAX_TOP)),
                new ParamSpec(
                        "sources",
                        "text",
                        false,
                        "Shops",
                        null,
                        "Comma separated shop names, for example tiki,tgdd,shopee. Empty means all configured shops."),
                new ParamSpec(
                        "vouchers",
                        "file",
                        false,
                        "Vouchers",
                        null,
                        "JSON file with a \"vouchers\" list. Empty uses PRICE_COMPARE_CONFIG."),
                new ParamSpec(
                        "model",
                        LlmModel.typeOf(LlmModel.specs()),
                        true,
                        "LLM model",
                        defaultModel(),
                        "Pick a model from the list.\nDefault of this field: DEV_DESK_DEFAULT_MODEL, when it is one of"
                                + " the listed models.\n" + config().configHint()),
                new ParamSpec(
                        "headless",
                        "boolean",
                        false,
                        "Headless",
                        "false",
                        "Shopee and Lazada need a visible browser; headless skips the login pause and may be blocked"));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        var products = productsOf(in.get("products"));
        var spec = specOf(in.get("model"));
        var headless = Boolean.parseBoolean(String.valueOf(in.get("headless")));
        var base = baseConfig(in.get("vouchers"));
        // Selenium resolves its services through the context class loader, also on the worker threads
        return PluginClassLoaderUtils.withPluginClassLoader(PriceCompareTool.class, () -> {
            PriceCompareConfig effective;
            try {
                var sources = PriceCompareAssembler.selectSources(base, namesOf(in.get("sources")));
                effective = base.withSources(sources).withTop(topOf(in.get("top"), base.top()));
            } catch (IllegalArgumentException e) {
                throw new ToolException(e.getMessage(), e);
            }
            var llm = llmFactory.apply(spec, config().lookup());
            try (var session = sessionFactory.create(effective, llm, DRIVERS, headless)) {
                var opened = session.openBrowsers();
                if (opened > 0) {
                    ctx.awaitContinue("%d browser(s) open. Log in to Shopee or Lazada if needed, then press Continue."
                            .formatted(opened));
                }
                var results = new ArrayList<PriceCompareResult>();
                for (var product : products) {
                    results.add(session.compare(product));
                }
                return toResult(results);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ToolException("Cancelled", e);
            }
        });
    }

    private static ToolResult toResult(List<PriceCompareResult> results) throws ToolException {
        var offers = results.stream().mapToInt(r -> r.offers().size()).sum();
        var failures = results.stream().flatMap(r -> r.failures().stream()).toList();
        var unpriced = results.stream().mapToInt(r -> r.unpriced().size()).sum();
        if (offers == 0 && unpriced == 0) {
            return ToolResult.fail("No offer found. " + String.join("; ", failures));
        }
        var file = new ToolFile("price-compare.zip", "application/zip", zip(results));
        var message = "Found %d offer(s) for %d product(s)".formatted(offers, results.size());
        if (unpriced > 0) {
            message += ", %d link(s) without a price".formatted(unpriced);
        }
        return failures.isEmpty() && unpriced == 0
                ? new ToolResult(true, file, message)
                : ToolResult.incomplete(file, message + ". Issues: " + String.join("; ", failures));
    }

    private static byte[] zip(List<PriceCompareResult> results) throws ToolException {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("price-compare");
            var csv = directory.resolve("report.csv");
            CsvReportWriter.write(csv, results);
            var bytes = new ByteArrayOutputStream();
            try (var out = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
                out.putNextEntry(new ZipEntry("report.md"));
                out.write(MarkdownReportWriter.write(results).getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
                out.putNextEntry(new ZipEntry("report.csv"));
                out.write(Files.readAllBytes(csv));
                out.closeEntry();
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new ToolException("Cannot build the report: " + e.getMessage(), e);
        } finally {
            if (directory != null) {
                deleteRecursively(directory);
            }
        }
    }

    private static List<String> productsOf(Object raw) throws ToolException {
        var products = raw == null
                ? List.<String>of()
                : Arrays.stream(raw.toString().split("\\R"))
                        .map(String::strip)
                        .filter(line -> !line.isEmpty())
                        .distinct()
                        .toList();
        if (products.isEmpty()) {
            throw new ToolException("Please enter at least one product name.");
        }
        if (products.size() > MAX_PRODUCTS) {
            throw new ToolException("At most %d products per run.".formatted(MAX_PRODUCTS));
        }
        return products;
    }

    private static List<String> namesOf(Object raw) {
        return raw == null || raw.toString().isBlank()
                ? List.of()
                : Arrays.stream(raw.toString().split("[,\\s]+"))
                        .map(String::strip)
                        .filter(name -> !name.isEmpty())
                        .toList();
    }

    private static int topOf(Object raw, int fallback) throws ToolException {
        if (raw == null || raw.toString().isBlank()) {
            return fallback;
        }
        int top;
        try {
            top = raw instanceof Number n
                    ? n.intValue()
                    : (int) Double.parseDouble(raw.toString().strip());
        } catch (NumberFormatException e) {
            throw new ToolException("Links per shop must be a number: " + raw, e);
        }
        if (top < MIN_TOP || top > MAX_TOP) {
            throw new ToolException("Links per shop must be between %d and %d".formatted(MIN_TOP, MAX_TOP));
        }
        return top;
    }

    private static PriceCompareConfig baseConfig(Object vouchers) throws ToolException {
        try {
            var fromEnv = PriceCompareConfig.fromEnv(System::getenv);
            if (vouchers instanceof ToolFile file && file.content() != null && file.content().length > 0) {
                var uploaded = PriceCompareConfig.parse(new String(file.content(), StandardCharsets.UTF_8));
                return fromEnv.withVouchers(uploaded.vouchers());
            }
            return fromEnv;
        } catch (RuntimeException e) {
            throw new ToolException("Invalid price compare config: " + e.getMessage(), e);
        }
    }

    private LlmSpec specOf(Object requested) throws ToolException {
        var model = requested == null || requested.toString().isBlank()
                ? defaultModel()
                : requested.toString().strip();
        if (model == null) {
            throw new ToolException("Choose an LLM model, or set " + ENV_DEFAULT_MODEL
                    + " to one of the listed models. " + config().configHint());
        }
        try {
            return LlmSpec.parse(model);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid LLM: " + e.getMessage(), e);
        }
    }

    private String defaultModel() {
        return config().defaultSpec(ENV_DEFAULT_MODEL, NO_IGNORED_ENV, LlmModel.specs()::contains);
    }

    private LlmEnvConfig config() {
        var current = config;
        if (current == null) {
            current = LlmEnvConfig.of(Path.of(System.getProperty("java.io.tmpdir"), "price-compare"));
            config = current;
        }
        return current;
    }

    private static void deleteRecursively(Path directory) {
        try (var paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // A leftover temp folder is harmless
        }
    }
}
