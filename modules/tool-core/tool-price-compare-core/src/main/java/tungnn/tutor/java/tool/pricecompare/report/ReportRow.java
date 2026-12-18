package tungnn.tutor.java.tool.pricecompare.report;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.core.model.Candidate;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.SourceType;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public record ReportRow(
        String product,
        String brand,
        String model,
        String variant,
        Integer rank,
        Status status,
        String shop,
        SourceType sourceType,
        String title,
        BigDecimal listPrice,
        BigDecimal salePrice,
        BigDecimal shippingFee,
        BigDecimal discount,
        BigDecimal estimatedLowest,
        BigDecimal priceWithoutVoucher,
        String promotions,
        String notes,
        Double matchScore,
        String url,
        String foundVia,
        Instant crawledAt) {

    public enum Status {
        PRICED,
        NO_PRICE,
        OTHER_VARIANT,
        NOT_FOUND
    }

    public static final List<String> HEADERS = List.of(
            "product",
            "brand",
            "model",
            "variant",
            "rank",
            "status",
            "shop",
            "sourceType",
            "title",
            "listPrice",
            "salePrice",
            "shippingFee",
            "discount",
            "estimatedLowest",
            "priceWithoutVoucher",
            "promotions",
            "notes",
            "matchScore",
            "url",
            "foundVia",
            "crawledAt");

    private static final String MARKETPLACE_NOTE =
            "Marketplace seller: price and warranty may differ from official goods";
    private static final String UNVERIFIED_VOUCHER_NOTE =
            "Your voucher is not verified on the page: test it in the cart";

    public static List<ReportRow> rowsOf(List<PriceCompareResult> results) {
        var rows = new ArrayList<ReportRow>();
        for (var result : results) {
            var before = rows.size();
            var rank = 1;
            var offers = result.offers().stream()
                    .sorted(Comparator.comparing(PricedOffer::finalPrice))
                    .toList();
            for (var priced : offers) {
                rows.add(pricedRow(result, priced, rank++));
            }
            result.unpriced().forEach(link -> rows.add(unpricedRow(result, link)));
            result.otherVariants().forEach(candidate -> rows.add(variantRow(result, candidate)));
            if (rows.size() == before) {
                rows.add(notFoundRow(result));
            }
        }
        return rows;
    }

    private static ReportRow pricedRow(PriceCompareResult result, PricedOffer priced, int rank) {
        var offer = priced.offer();
        var notes = new ArrayList<>(priced.notes());
        if (priced.usesUnverifiedVoucher()) {
            notes.add(UNVERIFIED_VOUCHER_NOTE);
        }
        if (offer.marketplace()) {
            notes.add(MARKETPLACE_NOTE);
        }
        var promotions = priced.applied().stream()
                .map(discount -> describe(discount, offer.source()))
                .toList();
        var query = result.query();
        return new ReportRow(
                query.rawName(),
                query.brand(),
                query.model(),
                query.variant(),
                rank,
                Status.PRICED,
                offer.source(),
                offer.sourceType(),
                offer.title(),
                offer.listPrice(),
                offer.salePrice(),
                offer.shippingFee(),
                priced.totalDiscount(),
                priced.finalPrice(),
                priced.priceWithoutUserVoucher(),
                String.join("; ", promotions),
                String.join("; ", notes),
                offer.matchScore(),
                offer.url(),
                offer.searchUrl(),
                offer.crawledAt());
    }

    private static ReportRow unpricedRow(PriceCompareResult result, UnpricedLink link) {
        var query = result.query();
        return new ReportRow(
                query.rawName(),
                query.brand(),
                query.model(),
                query.variant(),
                null,
                Status.NO_PRICE,
                link.source(),
                null,
                link.title(),
                null,
                null,
                null,
                null,
                null,
                null,
                "",
                link.reason(),
                null,
                link.url(),
                link.searchUrl(),
                null);
    }

    private static ReportRow variantRow(PriceCompareResult result, Candidate candidate) {
        var query = result.query();
        var note = candidate.price() == null
                ? "Other variant, for reference only"
                : "Other variant, for reference only; price taken from the search page";
        return new ReportRow(
                query.rawName(),
                query.brand(),
                query.model(),
                query.variant(),
                null,
                Status.OTHER_VARIANT,
                candidate.source(),
                null,
                candidate.title(),
                null,
                candidate.price(),
                null,
                null,
                null,
                null,
                "",
                note,
                null,
                candidate.url(),
                candidate.searchUrl(),
                null);
    }

    private static ReportRow notFoundRow(PriceCompareResult result) {
        var query = result.query();
        return new ReportRow(
                query.rawName(),
                query.brand(),
                query.model(),
                query.variant(),
                null,
                Status.NOT_FOUND,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "",
                "No offer found",
                null,
                null,
                null,
                null);
    }

    static String describe(AppliedDiscount discount, String offerSource) {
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

    Object[] toCsvRecord() {
        return new Object[] {
            product,
            brand,
            model,
            variant,
            rank,
            status,
            shop,
            sourceType,
            title,
            plain(listPrice),
            plain(salePrice),
            plain(shippingFee),
            plain(discount),
            plain(estimatedLowest),
            plain(priceWithoutVoucher),
            promotions,
            notes,
            matchScore == null ? null : "%.2f".formatted(matchScore),
            url,
            foundVia,
            crawledAt
        };
    }

    private static String plain(BigDecimal amount) {
        return amount == null ? null : amount.toPlainString();
    }
}
