package tungnn.tutor.java.tool.hub.plugin.pricecompare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.pricecompare.config.PriceCompareConfig;
import tungnn.tutor.java.tool.pricecompare.core.model.Offer;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

class PriceCompareToolTest {

    private static final String MODEL = "ollama-qwen3-8b";

    private final List<PriceCompareConfig> seen = new ArrayList<>();

    @Test
    void shouldReturnAZipWithBothReports() throws Exception {
        var result = tool(true).execute(mock(ToolContext.class), input("iPhone 16 Pro 256GB\n\nSony WH-1000XM5"));

        assertThat(result.success()).isTrue();
        assertThat(result.incomplete()).isFalse();
        var file = (ToolFile) result.data();
        assertThat(entries(file)).containsExactly("report.md", "report.csv");
    }

    @Test
    void shouldMarkTheResultIncompleteWhenAShopFailed() throws Exception {
        var result = tool(false).execute(mock(ToolContext.class), input("iPhone 16 Pro 256GB"));

        assertThat(result.success()).isTrue();
        assertThat(result.incomplete()).isTrue();
        assertThat(result.message()).contains("tgdd: search failed");
    }

    @Test
    void shouldStillReturnTheReportWhenOnlyUnpricedLinksWereFound() throws Exception {
        var tool = new PriceCompareTool(
                (config, llm, drivers, headless) -> new UnpricedSession(), (spec, env) -> mock(LlmClient.class));

        var result = tool.execute(mock(ToolContext.class), input("iPhone 16 Pro 256GB"));

        assertThat(result.success()).isTrue();
        assertThat(result.incomplete()).isTrue();
        assertThat(result.message()).contains("1 link(s) without a price");
        assertThat(entries((ToolFile) result.data())).containsExactly("report.md", "report.csv");
    }

    @Test
    void shouldLimitTheShopsAndLinksPerShop() throws Exception {
        var in = input("iPhone 16 Pro 256GB");
        in.put("sources", "tiki, tgdd");
        in.put("top", "5");

        tool(true).execute(mock(ToolContext.class), in);

        assertThat(seen).singleElement().satisfies(config -> {
            assertThat(config.sources()).extracting(s -> s.name()).containsExactly("tiki", "tgdd");
            assertThat(config.top()).isEqualTo(5);
        });
    }

    @Test
    void shouldRejectBlankProductsAndUnknownShops() {
        var tool = tool(true);
        var blank = input("  \n ");
        var unknown = input("x");
        unknown.put("sources", "nowhere");

        assertThatThrownBy(() -> tool.execute(mock(ToolContext.class), blank)).isInstanceOf(ToolException.class);
        assertThatThrownBy(() -> tool.execute(mock(ToolContext.class), unknown))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("nowhere");
    }

    @Test
    void shouldExposeAModelParameter() {
        assertThat(tool(true).params()).extracting(p -> p.name()).contains("products", "model", "headless");
    }

    private PriceCompareTool tool(boolean clean) {
        return new PriceCompareTool(
                (config, llm, drivers, headless) -> {
                    seen.add(config);
                    return new FakeSession(clean);
                },
                (spec, env) -> mock(LlmClient.class));
    }

    private static HashMap<String, Object> input(String products) {
        var in = new HashMap<String, Object>();
        in.put("products", products);
        in.put("model", MODEL);
        return in;
    }

    private static List<String> entries(ToolFile file) throws Exception {
        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(file.content()), StandardCharsets.UTF_8)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    private record UnpricedSession() implements PriceCompareSession {

        @Override
        public int openBrowsers() {
            return 0;
        }

        @Override
        public PriceCompareResult compare(String product) {
            return new PriceCompareResult(
                    ProductQuery.raw(product),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(new UnpricedLink(
                            "tiki", product, "https://tiki.vn/p1", "no price found on the page", null)),
                    List.of());
        }

        @Override
        public void close() {}
    }

    private record FakeSession(boolean clean) implements PriceCompareSession {

        @Override
        public int openBrowsers() {
            return 0;
        }

        @Override
        public PriceCompareResult compare(String product) {
            var offer = new Offer(
                    "tiki",
                    "https://tiki.vn/p1",
                    product,
                    null,
                    new BigDecimal("1000000"),
                    List.of(),
                    null,
                    Instant.EPOCH,
                    1,
                    "ok");
            return new PriceCompareResult(
                    ProductQuery.raw(product),
                    List.of(new PricedOffer(offer, new BigDecimal("1000000"), List.of())),
                    List.of(),
                    clean ? List.of() : List.of("tgdd: search failed (blocked)"));
        }

        @Override
        public void close() {}
    }
}
