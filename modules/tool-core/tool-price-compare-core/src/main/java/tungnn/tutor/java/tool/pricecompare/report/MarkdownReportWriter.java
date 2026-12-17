package tungnn.tutor.java.tool.pricecompare.report;

import java.util.List;
import java.util.stream.Collectors;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public final class MarkdownReportWriter {

    private MarkdownReportWriter() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String write(List<PriceCompareResult> results) {
        var out = new StringBuilder("# Price comparison\n");
        for (var result : results) {
            out.append("\n## ").append(result.query().rawName()).append("\n\n");
            if (result.offers().isEmpty()) {
                out.append("No offer found.\n");
            } else {
                out.append("| # | Shop | Product | List | Sale | Discount | Final | Applied | Match |\n");
                out.append("| --- | --- | --- | ---: | ---: | ---: | ---: | --- | --- |\n");
                var rank = 1;
                for (var priced : result.offers()) {
                    var offer = priced.offer();
                    var applied = priced.applied().stream()
                            .map(MarkdownReportWriter::describe)
                            .collect(Collectors.joining("; "));
                    out.append("| %d | %s | [%s](%s) | %s | %s | %s | **%s** | %s | %.0f%% |%n"
                            .formatted(
                                    rank++,
                                    offer.source(),
                                    escape(offer.title()),
                                    offer.url(),
                                    ReportFormatUtils.vnd(offer.listPrice()),
                                    ReportFormatUtils.vnd(offer.salePrice()),
                                    ReportFormatUtils.vnd(priced.totalDiscount()),
                                    ReportFormatUtils.vnd(priced.finalPrice()),
                                    escape(applied),
                                    offer.matchScore() * 100));
                }
            }
            if (!result.rejected().isEmpty()) {
                out.append("\n### Rejected\n\n");
                result.rejected()
                        .forEach(r ->
                                out.append("- %s: %s (%s)%n".formatted(r.source(), escape(r.title()), r.reason())));
            }
            if (!result.failures().isEmpty()) {
                out.append("\n### Failures\n\n");
                result.failures().forEach(f -> out.append("- ").append(f).append('\n'));
            }
        }
        return out.toString();
    }

    private static String describe(AppliedDiscount discount) {
        return discount.label() + " (-" + ReportFormatUtils.vnd(discount.amount()) + ")";
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("|", "\\|").replace("\n", " ");
    }
}
