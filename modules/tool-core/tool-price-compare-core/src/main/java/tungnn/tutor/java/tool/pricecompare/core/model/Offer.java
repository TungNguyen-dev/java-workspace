package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record Offer(
        String source,
        String url,
        String title,
        BigDecimal listPrice,
        BigDecimal salePrice,
        List<Promotion> pagePromotions,
        BigDecimal shippingFee,
        Instant crawledAt,
        double matchScore,
        String matchReason,
        List<String> notes,
        SourceType sourceType,
        String searchUrl) {

    public Offer {
        pagePromotions = pagePromotions == null ? List.of() : List.copyOf(pagePromotions);
        notes = notes == null ? List.of() : List.copyOf(notes);
        sourceType = sourceType == null ? SourceType.SHOP : sourceType;
    }

    public Offer(
            String source,
            String url,
            String title,
            BigDecimal listPrice,
            BigDecimal salePrice,
            List<Promotion> pagePromotions,
            BigDecimal shippingFee,
            Instant crawledAt,
            double matchScore,
            String matchReason) {
        this(
                source,
                url,
                title,
                listPrice,
                salePrice,
                pagePromotions,
                shippingFee,
                crawledAt,
                matchScore,
                matchReason,
                List.of(),
                SourceType.SHOP,
                null);
    }

    public Offer withMatch(double score, String reason) {
        return new Offer(
                source,
                url,
                title,
                listPrice,
                salePrice,
                pagePromotions,
                shippingFee,
                crawledAt,
                score,
                reason,
                notes,
                sourceType,
                searchUrl);
    }

    public Offer withOrigin(SourceType type, String foundVia) {
        return new Offer(
                source,
                url,
                title,
                listPrice,
                salePrice,
                pagePromotions,
                shippingFee,
                crawledAt,
                matchScore,
                matchReason,
                notes,
                type,
                foundVia);
    }

    public boolean marketplace() {
        return sourceType == SourceType.MARKETPLACE;
    }

    public BigDecimal basePrice() {
        return salePrice != null ? salePrice : listPrice;
    }
}
