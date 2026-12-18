package tungnn.tutor.java.tool.pricecompare.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.core.model.Candidate;
import tungnn.tutor.java.tool.pricecompare.core.model.DiscountType;
import tungnn.tutor.java.tool.pricecompare.core.model.Offer;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.core.model.Promotion;
import tungnn.tutor.java.tool.pricecompare.core.model.RejectedCandidate;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;
import tungnn.tutor.java.tool.pricecompare.core.model.SourceType;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

class ReportWritersTest {

    private static final String SEARCH = "https://tiki.vn/search?q=iphone";
    private static final Instant CRAWLED = Instant.parse("2026-12-18T00:00:00Z");

    private final Promotion promotion = new Promotion(
            "Shop 5%",
            null,
            Scope.SHOP,
            DiscountType.PERCENT,
            new BigDecimal("5"),
            new BigDecimal("500000"),
            new BigDecimal("1000000"),
            LocalDate.of(2027, 3, 31),
            "SALE5",
            "members only",
            null);

    private final PricedOffer tiki = new PricedOffer(
            new Offer(
                    "tiki",
                    "https://tiki.vn/p1",
                    "iPhone | 16, Pro",
                    new BigDecimal("29990000"),
                    new BigDecimal("26990000"),
                    List.of(),
                    null,
                    CRAWLED,
                    1,
                    "ok",
                    List.of(),
                    SourceType.SHOP,
                    SEARCH),
            new BigDecimal("26890000"),
            List.of(new AppliedDiscount("card", Scope.PAYMENT, new BigDecimal("100000"))));

    private final PricedOffer shopee = new PricedOffer(
            new Offer(
                    "shopee",
                    "https://shopee.vn/p1",
                    "iPhone 16 Pro",
                    null,
                    new BigDecimal("26000000"),
                    List.of(),
                    null,
                    CRAWLED,
                    0.9,
                    "ok",
                    List.of(),
                    SourceType.MARKETPLACE,
                    "https://html.duckduckgo.com/html/?q=iphone"),
            new BigDecimal("25350000"),
            List.of(new AppliedDiscount("Shop 5%", Scope.SHOP, new BigDecimal("650000"), promotion, true)),
            List.of("Free case not counted"),
            new BigDecimal("26000000"));

    private final PriceCompareResult found = new PriceCompareResult(
            new ProductQuery("iPhone 16 Pro 256GB", "Apple", "iPhone 16 Pro", "256GB", List.of(), List.of()),
            List.of(tiki, shopee),
            List.of(new RejectedCandidate("tgdd", "iPhone case", "https://tgdd.vn/case", "accessory")),
            List.of("lazada: search failed (blocked)"),
            List.of(new UnpricedLink("fptshop", "iPhone 16 Pro", "https://fpt.vn/p", "no price found", SEARCH)),
            List.of(new Candidate("tiki", "iPhone 16 Pro Max", "https://tiki.vn/max", null, SEARCH)));

    private final PriceCompareResult nothing = new PriceCompareResult(
            ProductQuery.raw("Unknown gadget"), List.of(), List.of(), List.of("tiki: no matching product found"));

    @Test
    void shouldBuildOneFlatRowPerSourceInTheDocumentedOrder() {
        var rows = ReportRow.rowsOf(List.of(found, nothing));

        assertThat(rows)
                .extracting(ReportRow::status)
                .containsExactly(
                        ReportRow.Status.PRICED,
                        ReportRow.Status.PRICED,
                        ReportRow.Status.NO_PRICE,
                        ReportRow.Status.OTHER_VARIANT,
                        ReportRow.Status.NOT_FOUND);
        assertThat(rows).extracting(ReportRow::shop).containsExactly("shopee", "tiki", "fptshop", "tiki", null);
        assertThat(rows).extracting(ReportRow::rank).containsExactly(1, 2, null, null, null);
        assertThat(rows.get(0).brand()).isEqualTo("Apple");
        assertThat(rows.get(0).notes())
                .contains("Free case not counted")
                .contains("Your voucher is not verified")
                .contains("Marketplace seller");
        assertThat(rows.get(0).promotions())
                .isEqualTo("Shop 5% [SALE5] -650.000 đ (shop shopee, expires 2027-03-31, min order 1.000.000 đ,"
                        + " max 500.000 đ, members only, your voucher, unverified)");
    }

    @Test
    void shouldWriteOneMarkdownTableWithSourcesAndWithoutPerProductSections() {
        var markdown = MarkdownReportWriter.write(List.of(found, nothing));

        assertThat(markdown)
                .contains("| # | Product | Shop | Type | Title | Status | Listed | Estimated lowest |"
                        + " Promotions & notes | Link | Found via | Crawled at |")
                .contains("iPhone \\| 16, Pro")
                .contains("**26.890.000 đ**")
                .contains("[Open](https://tiki.vn/p1)")
                .contains("[Search](" + SEARCH + ")")
                .contains("2026-12-18T00:00:00Z")
                .contains("See the page")
                .contains("NOT_FOUND")
                .contains("check the final price in the cart before buying")
                .contains("## Rejected")
                .contains("iPhone 16 Pro 256GB / tgdd: iPhone case (accessory)")
                .contains("## Failures")
                .contains("Unknown gadget: tiki: no matching product found")
                .doesNotContain("Cheapest:")
                .doesNotContain("### ");
        assertThat(markdown.split("\\| # \\|", -1)).hasSize(2);
        assertThat(markdown.indexOf("| 1 |")).isLessThan(markdown.indexOf("| 2 |"));
        assertThat(markdown.indexOf("| 2 |")).isLessThan(markdown.indexOf("| - | iPhone 16 Pro 256GB | fptshop"));
    }

    @Test
    void shouldCapOtherVariantRowsInMarkdownButNotInCsv(@TempDir Path dir) throws Exception {
        var variants = new ArrayList<Candidate>();
        for (var i = 0; i < 12; i++) {
            variants.add(new Candidate("tiki", "variant " + i, "https://tiki.vn/v" + i, null, SEARCH));
        }
        var result = new PriceCompareResult(
                ProductQuery.raw("iPhone 16"), List.of(), List.of(), List.of(), List.of(), variants);

        var markdown = MarkdownReportWriter.write(List.of(result));
        var file = dir.resolve("report.csv");
        CsvReportWriter.write(file, List.of(result));

        assertThat(markdown).contains("variant 9").doesNotContain("variant 10");
        assertThat(markdown).contains("2 more variant(s) of iPhone 16 are in report.csv");
        assertThat(Files.readAllLines(file)).hasSize(13);
    }

    @Test
    void shouldWriteTheSameRowsToCsvWithABomAndQuotedCells(@TempDir Path dir) throws Exception {
        var file = dir.resolve("report.csv");

        CsvReportWriter.write(file, List.of(found, nothing));

        var bytes = Files.readAllBytes(file);
        assertThat(bytes).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertThat(lines.get(0).substring(1)).isEqualTo(String.join(",", ReportRow.HEADERS));
        assertThat(lines).hasSize(6);
        assertThat(lines.get(1))
                .contains("25350000")
                .contains("26000000")
                .contains("MARKETPLACE")
                .contains("SALE5")
                .contains("https://shopee.vn/p1")
                .contains("https://html.duckduckgo.com/html/?q=iphone")
                .contains("2026-12-18T00:00:00Z");
        assertThat(lines.get(2)).contains("\"iPhone | 16, Pro\"").contains("26890000");
        assertThat(lines.get(3)).contains("NO_PRICE").contains("no price found").contains(SEARCH);
        assertThat(lines.get(5)).contains("NOT_FOUND");
        assertThat(String.join("\n", lines)).doesNotContain("Rejected").doesNotContain("search failed");
    }
}
