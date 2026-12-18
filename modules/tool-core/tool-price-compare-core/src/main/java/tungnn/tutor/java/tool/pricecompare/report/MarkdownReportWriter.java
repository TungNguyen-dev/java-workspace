package tungnn.tutor.java.tool.pricecompare.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public final class MarkdownReportWriter {

    private static final String NO_PRICE = "See the page";
    private static final int MAX_OTHER_VARIANTS = 10;

    private MarkdownReportWriter() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String write(List<PriceCompareResult> results) {
        var out = new StringBuilder("# Price comparison\n");
        for (var result : results) {
            out.append("\n## ").append(result.query().rawName()).append("\n\n");
            if (result.offers().isEmpty() && result.unpriced().isEmpty()) {
                out.append("No offer found.\n");
            } else {
                appendTable(out, result);
            }
            appendOtherVariants(out, result);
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

    private static void appendTable(StringBuilder out, PriceCompareResult result) {
        var offers = result.offers().stream()
                .sorted(Comparator.comparing(PricedOffer::finalPrice))
                .toList();
        out.append("| # | Shop | Product | Listed price | Estimated lowest | How computed / conditions | Link |\n");
        out.append("| --- | --- | --- | ---: | ---: | --- | --- |\n");
        var rank = 1;
        for (var priced : offers) {
            var offer = priced.offer();
            var listed = offer.listPrice() != null ? offer.listPrice() : offer.salePrice();
            out.append("| %d | %s | %s | %s | **%s** | %s | [Open](%s) |%n"
                    .formatted(
                            rank++,
                            offer.source(),
                            escape(offer.title()),
                            ReportFormatUtils.vnd(listed),
                            ReportFormatUtils.vnd(priced.finalPrice()),
                            escape(explain(priced)),
                            offer.url()));
        }
        for (var link : result.unpriced()) {
            out.append("| - | %s | %s | %s | %s | %s | [Open](%s) |%n"
                    .formatted(
                            link.source(),
                            escape(link.title()),
                            NO_PRICE,
                            NO_PRICE,
                            escape(link.reason()),
                            link.url()));
        }
        if (!offers.isEmpty()) {
            out.append('\n').append(summary(offers)).append('\n');
        }
    }

    static String explain(PricedOffer priced) {
        var offer = priced.offer();
        var parts = new ArrayList<String>();
        if (offer.listPrice() != null && offer.salePrice() != null) {
            parts.add("Sale price " + ReportFormatUtils.vnd(offer.salePrice()));
        }
        if (offer.shippingFee() != null && offer.shippingFee().signum() > 0) {
            parts.add("Shipping " + ReportFormatUtils.vnd(offer.shippingFee()));
        }
        priced.applied().forEach(discount -> parts.add(describe(discount, offer.source())));
        if (priced.applied().isEmpty()) {
            parts.add("No discount applied");
        }
        if (priced.usesUnverifiedVoucher()) {
            parts.add("Your voucher is not verified on the page: test it in the cart; without it the price is "
                    + ReportFormatUtils.vnd(priced.priceWithoutUserVoucher()));
        }
        parts.addAll(priced.notes());
        if (offer.marketplace()) {
            parts.add("Marketplace seller: price and warranty may differ from official goods");
        }
        return String.join("; ", parts);
    }

    private static String describe(AppliedDiscount discount, String offerSource) {
        var text = new StringBuilder(discount.label());
        if (discount.code() != null) {
            text.append(" [").append(discount.code()).append(']');
        }
        text.append(" -").append(ReportFormatUtils.vnd(discount.amount()));
        var details = new ArrayList<String>();
        var promotion = discount.promotion();
        var shop = promotion == null
                        || promotion.source() == null
                        || promotion.source().isBlank()
                ? offerSource
                : promotion.source();
        details.add("shop " + shop);
        if (promotion != null) {
            if (promotion.expires() != null) {
                details.add("expires " + promotion.expires());
            }
            if (promotion.minOrder() != null) {
                details.add("min order " + ReportFormatUtils.vnd(promotion.minOrder()));
            }
            if (promotion.cap() != null) {
                details.add("max " + ReportFormatUtils.vnd(promotion.cap()));
            }
            if (promotion.conditions() != null) {
                details.add(promotion.conditions());
            }
        }
        if (discount.userVoucher()) {
            details.add("your voucher, unverified");
        }
        return text + " (" + String.join(", ", details) + ")";
    }

    static String summary(List<PricedOffer> sortedOffers) {
        var cheapest = sortedOffers.get(0);
        var sentences = new ArrayList<String>();
        sentences.add("Cheapest: %s at %s."
                .formatted(cheapest.offer().source(), ReportFormatUtils.vnd(cheapest.finalPrice())));
        if (sortedOffers.size() > 1) {
            var dearest = sortedOffers.get(sortedOffers.size() - 1);
            var gap = dearest.finalPrice().subtract(cheapest.finalPrice());
            var percent = cheapest.finalPrice().signum() == 0
                    ? BigDecimal.ZERO
                    : gap.multiply(BigDecimal.valueOf(100)).divide(cheapest.finalPrice(), 0, RoundingMode.HALF_UP);
            sentences.add("The most expensive of the %d offers costs %s more (%s%%)."
                    .formatted(sortedOffers.size(), ReportFormatUtils.vnd(gap), percent.toPlainString()));
        }
        var unverified =
                sortedOffers.stream().filter(PricedOffer::usesUnverifiedVoucher).count();
        if (unverified > 0) {
            sentences.add("%d of %d estimates depend on a voucher that is not verified on the page."
                    .formatted(unverified, sortedOffers.size()));
        }
        var crawledAt = sortedOffers.stream()
                .map(priced -> priced.offer().crawledAt())
                .filter(instant -> instant != null)
                .max(Comparator.<Instant>naturalOrder());
        sentences.add(
                "Prices were read" + crawledAt.map(instant -> " at " + instant).orElse("")
                        + " and change often: check the final price in the cart before buying.");
        return String.join(" ", sentences);
    }

    private static void appendOtherVariants(StringBuilder out, PriceCompareResult result) {
        if (result.otherVariants().isEmpty()) {
            return;
        }
        out.append("\n### Other variants (reference only)\n\n");
        out.append("| Shop | Product | Price on the search page | Link |\n");
        out.append("| --- | --- | ---: | --- |\n");
        result.otherVariants().stream()
                .limit(MAX_OTHER_VARIANTS)
                .forEach(candidate -> out.append("| %s | %s | %s | [Open](%s) |%n"
                        .formatted(
                                candidate.source(),
                                escape(candidate.title()),
                                candidate.price() == null ? NO_PRICE : ReportFormatUtils.vnd(candidate.price()),
                                candidate.url())));
        var more = result.otherVariants().size() - MAX_OTHER_VARIANTS;
        if (more > 0) {
            out.append("\n").append(more).append(" more variant(s) not shown.\n");
        }
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("|", "\\|").replace("\n", " ");
    }
}
