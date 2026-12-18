package tungnn.tutor.java.tool.pricecompare.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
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
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

class ReportWritersTest {

    private final PriceCompareResult result = new PriceCompareResult(
            ProductQuery.raw("iPhone 16 Pro 256GB"),
            List.of(new PricedOffer(
                    new Offer(
                            "tiki",
                            "https://tiki.vn/p1",
                            "iPhone | 16",
                            new BigDecimal("29990000"),
                            new BigDecimal("26990000"),
                            List.of(),
                            null,
                            Instant.EPOCH,
                            1,
                            "ok"),
                    new BigDecimal("26890000"),
                    List.of(new AppliedDiscount("card", Scope.PAYMENT, new BigDecimal("100000"))))),
            List.of(),
            List.of("tgdd: search failed (blocked)"));

    @Test
    void shouldWriteMarkdownWithEscapedCellsAndFailures() {
        var markdown = MarkdownReportWriter.write(List.of(result));

        assertThat(markdown)
                .contains("## iPhone 16 Pro 256GB")
                .contains("iPhone \\| 16")
                .contains("| Listed price | Estimated lowest | How computed / conditions | Link |")
                .contains("**26.890.000 đ**")
                .contains("[Open](https://tiki.vn/p1)")
                .contains("tgdd: search failed");
    }

    @Test
    void shouldWriteOneCsvRowPerOffer(@TempDir Path dir) throws Exception {
        var file = dir.resolve("report.csv");

        CsvReportWriter.write(file, List.of(result));

        var lines = Files.readAllLines(file);
        assertThat(lines).hasSize(2);
        assertThat(lines.get(0)).contains("finalPrice");
        assertThat(lines.get(1)).contains("26890000").contains("https://tiki.vn/p1");
    }

    @Test
    void shouldExplainDiscountsFlagMarketplacesAndListUnpricedLinksLast() {
        var promotion = new Promotion(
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
        var offer = new Offer(
                "shopee",
                "https://shopee.vn/p1",
                "item",
                new BigDecimal("1000000"),
                new BigDecimal("900000"),
                List.of(),
                null,
                Instant.parse("2026-12-18T00:00:00Z"),
                1,
                "ok",
                List.of("Free gift not counted"),
                true);
        var priced = new PricedOffer(
                offer,
                new BigDecimal("855000"),
                List.of(new AppliedDiscount("Shop 5%", Scope.SHOP, new BigDecimal("45000"), promotion, true)),
                List.of("Free gift not counted"),
                new BigDecimal("900000"));
        var cheaper = new PricedOffer(
                new Offer(
                        "tgdd",
                        "https://tgdd.vn/p",
                        "item",
                        null,
                        new BigDecimal("880000"),
                        List.of(),
                        null,
                        Instant.EPOCH,
                        1,
                        "ok"),
                new BigDecimal("880000"),
                List.of());
        var report = new PriceCompareResult(
                ProductQuery.raw("item"),
                List.of(cheaper, priced),
                List.of(),
                List.of(),
                List.of(new UnpricedLink("fptshop", "item", "https://fpt.vn/p", "no price found on the page")),
                List.of(new Candidate("tiki", "item Pro", "https://tiki.vn/pro", null)));

        var markdown = MarkdownReportWriter.write(List.of(report));

        assertThat(markdown)
                .contains("Shop 5% [SALE5] -45.000 đ (shop shopee, expires 2027-03-31, min order 1.000.000 đ,"
                        + " max 500.000 đ, members only, your voucher, unverified)")
                .contains("without it the price is 900.000 đ")
                .contains("Marketplace seller: price and warranty may differ from official goods")
                .contains("Free gift not counted")
                .contains("Cheapest: shopee at 855.000 đ.")
                .contains("1 of 2 estimates depend on a voucher that is not verified")
                .contains("check the final price in the cart before buying")
                .contains("### Other variants (reference only)")
                .contains("| - | fptshop | item | See the page | See the page | no price found on the page |");
        assertThat(markdown.indexOf("| 1 | shopee")).isLessThan(markdown.indexOf("| 2 | tgdd"));
        assertThat(markdown.indexOf("| 2 | tgdd")).isLessThan(markdown.indexOf("| - | fptshop"));
    }

    @Test
    void shouldWriteUnpricedLinksAndCodesToCsv(@TempDir Path dir) throws Exception {
        var promotion = new Promotion(
                "Shop",
                null,
                Scope.SHOP,
                DiscountType.FIXED,
                new BigDecimal("1000"),
                null,
                null,
                null,
                "SALE1",
                null,
                null);
        var offer = new Offer(
                "lazada",
                "https://lazada.vn/p",
                "item",
                null,
                new BigDecimal("5000"),
                List.of(),
                null,
                Instant.EPOCH,
                1,
                "ok",
                List.of(),
                true);
        var report = new PriceCompareResult(
                ProductQuery.raw("item"),
                List.of(new PricedOffer(
                        offer,
                        new BigDecimal("4000"),
                        List.of(new AppliedDiscount("Shop", Scope.SHOP, new BigDecimal("1000"), promotion, false)))),
                List.of(),
                List.of(),
                List.of(new UnpricedLink("fptshop", "item", "https://fpt.vn/p", "no price found on the page")),
                List.of());
        var file = dir.resolve("report.csv");

        CsvReportWriter.write(file, List.of(report));

        var lines = Files.readAllLines(file);
        assertThat(lines).hasSize(3);
        assertThat(lines.get(0)).contains("notes").contains("codes").contains("marketplace");
        assertThat(lines.get(1)).contains("SALE1").contains("true");
        assertThat(lines.get(2)).contains("https://fpt.vn/p").contains("no price found on the page");
    }
}
