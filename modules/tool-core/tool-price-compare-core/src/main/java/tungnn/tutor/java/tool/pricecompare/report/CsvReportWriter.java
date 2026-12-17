package tungnn.tutor.java.tool.pricecompare.report;

import java.nio.file.Path;
import java.util.List;
import tungnn.tutor.java.csv.CsvUtils;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public final class CsvReportWriter {

    private static final List<String> HEADERS = List.of(
            "product",
            "shop",
            "title",
            "url",
            "listPrice",
            "salePrice",
            "shippingFee",
            "discount",
            "finalPrice",
            "matchScore");

    private CsvReportWriter() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static void write(Path file, List<PriceCompareResult> results) {
        var rows = results.stream()
                .flatMap(result -> result.offers().stream()
                        .map(offer -> new Row(result.query().rawName(), offer)))
                .toList();
        CsvUtils.writeStream(
                file,
                rows.stream(),
                HEADERS,
                CsvReportWriter::toRow,
                tungnn.tutor.java.csv.CsvFormatUtils.defaultFormat());
    }

    private static Object[] toRow(Row row) {
        PricedOffer priced = row.offer();
        var offer = priced.offer();
        return new Object[] {
            row.product(),
            offer.source(),
            offer.title(),
            offer.url(),
            offer.listPrice(),
            offer.salePrice(),
            offer.shippingFee(),
            priced.totalDiscount(),
            priced.finalPrice(),
            "%.2f".formatted(offer.matchScore())
        };
    }

    private record Row(String product, PricedOffer offer) {}
}
