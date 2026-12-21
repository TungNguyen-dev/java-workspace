package tungnn.tutor.java.tool.pricecompare.report;

import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public final class MarkdownReportWriter {

    private static final String NO_PRICE = "See the page";
    private static final int MAX_OTHER_VARIANTS = 10;

    private MarkdownReportWriter() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String write(List<PriceCompareResult> results) {
        var out = new StringBuilder("# Price comparison\n\n");
        out.append("| # | Product | Shop | Type | Title | Status | Listed | Estimated lowest | Promotions & notes |")
                .append(" Link | Found via | Crawled at |\n");
        out.append("| ---: | --- | --- | --- | --- | --- | ---: | ---: | --- | --- | --- | --- |\n");
        var shownVariants = new HashMap<String, Integer>();
        var hidden = new HashMap<String, Integer>();
        for (var row : ReportRow.rowsOf(results)) {
            if (row.status() == ReportRow.Status.OTHER_VARIANT
                    && shownVariants.merge(row.product(), 1, Integer::sum) > MAX_OTHER_VARIANTS) {
                hidden.merge(row.product(), 1, Integer::sum);
                continue;
            }
            appendRow(out, row);
        }
        out.append("\nPrices are estimates and change often: check the final price in the cart before buying.\n");
        hidden.forEach((product, count) ->
                out.append("\n%d more variant(s) of %s are in report.csv.\n".formatted(count, escape(product))));
        appendRejected(out, results);
        appendFailures(out, results);
        return out.toString();
    }

    private static void appendRow(StringBuilder out, ReportRow row) {
        var priced = row.status() == ReportRow.Status.PRICED;
        var listed = row.listPrice() != null ? row.listPrice() : row.salePrice();
        var details = Stream.of(row.promotions(), row.notes())
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("; "));
        out.append("| %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | %s |%n"
                .formatted(
                        row.rank() == null ? "-" : row.rank(),
                        escape(row.product()),
                        cell(row.shop()),
                        row.sourceType() == null ? "" : row.sourceType(),
                        escape(row.title()),
                        row.status(),
                        listed == null
                                ? (row.status() == ReportRow.Status.NOT_FOUND ? "" : NO_PRICE)
                                : ReportFormatUtils.vnd(listed),
                        priced
                                ? "**" + ReportFormatUtils.vnd(row.estimatedLowest()) + "**"
                                : (row.status() == ReportRow.Status.NO_PRICE ? NO_PRICE : "-"),
                        escape(details),
                        row.url() == null ? "" : "[Open](" + row.url() + ")",
                        row.foundVia() == null ? "" : "[Search](" + row.foundVia() + ")",
                        row.crawledAt() == null ? "" : row.crawledAt()));
    }

    private static void appendRejected(StringBuilder out, List<PriceCompareResult> results) {
        var rejected = results.stream()
                .flatMap(result -> result.rejected().stream()
                        .map(r -> "- %s / %s: %s (%s)"
                                .formatted(
                                        escape(result.query().rawName()), r.source(), escape(r.title()), r.reason())))
                .toList();
        if (!rejected.isEmpty()) {
            out.append("\n## Rejected\n\n");
            rejected.forEach(line -> out.append(line).append('\n'));
        }
    }

    private static void appendFailures(StringBuilder out, List<PriceCompareResult> results) {
        var failures = results.stream()
                .flatMap(result -> result.failures().stream()
                        .map(f -> "- %s: %s".formatted(escape(result.query().rawName()), f)))
                .toList();
        if (!failures.isEmpty()) {
            out.append("\n## Failures\n\n");
            failures.forEach(line -> out.append(line).append('\n'));
        }
    }

    private static String cell(String text) {
        return text == null ? "" : escape(text);
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("|", "\\|").replace("\n", " ");
    }
}
