package tungnn.tutor.java.tool.pricecompare.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.core.model.Offer;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;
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
                .contains("**26.890.000 ₫**")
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
}
