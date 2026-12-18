package tungnn.tutor.java.tool.pricecompare.report;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import tungnn.tutor.java.csv.CsvFormatUtils;
import tungnn.tutor.java.csv.CsvUtils;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;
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
            "matchScore",
            "notes",
            "codes",
            "marketplace");

    private CsvReportWriter() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static void write(Path file, List<PriceCompareResult> results) {
        var rows = results.stream()
                .flatMap(result -> Stream.concat(
                        result.offers().stream()
                                .map(offer -> pricedRow(result.query().rawName(), offer)),
                        result.unpriced().stream()
                                .map(link -> unpricedRow(result.query().rawName(), link))))
                .toList();
        CsvUtils.writeStream(file, rows.stream(), HEADERS, row -> row, CsvFormatUtils.defaultFormat());
    }

    private static Object[] pricedRow(String product, PricedOffer priced) {
        var offer = priced.offer();
        var notes = new ArrayList<>(priced.notes());
        if (priced.usesUnverifiedVoucher()) {
            notes.add("Unverified voucher: the price without it is "
                    + priced.priceWithoutUserVoucher().toPlainString());
        }
        var codes = priced.applied().stream()
                .map(AppliedDiscount::code)
                .filter(Objects::nonNull)
                .toList();
        return new Object[] {
            product,
            offer.source(),
            offer.title(),
            offer.url(),
            offer.listPrice(),
            offer.salePrice(),
            offer.shippingFee(),
            priced.totalDiscount(),
            priced.finalPrice(),
            "%.2f".formatted(offer.matchScore()),
            String.join("; ", notes),
            String.join("; ", codes),
            offer.marketplace()
        };
    }

    private static Object[] unpricedRow(String product, UnpricedLink link) {
        return new Object[] {
            product,
            link.source(),
            link.title(),
            link.url(),
            null,
            null,
            null,
            null,
            null,
            null,
            link.reason(),
            "",
            false
        };
    }
}
