package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.math.BigDecimal;
import java.util.List;

public record LlmOfferData(
        String title,
        BigDecimal listPrice,
        BigDecimal salePrice,
        BigDecimal shippingFee,
        List<Promotion> promotions,
        List<String> notes,
        BigDecimal flashPrice,
        BigDecimal regularPrice) {

    public LlmOfferData(
            String title,
            BigDecimal listPrice,
            BigDecimal salePrice,
            BigDecimal shippingFee,
            List<Promotion> promotions) {
        this(title, listPrice, salePrice, shippingFee, promotions, null, null, null);
    }

    public record Promotion(
            String label,
            String scope,
            String type,
            BigDecimal value,
            BigDecimal cap,
            BigDecimal minOrder,
            String code,
            String conditions,
            String expires,
            Boolean stackable) {

        public Promotion(
                String label, String scope, String type, BigDecimal value, BigDecimal cap, BigDecimal minOrder) {
            this(label, scope, type, value, cap, minOrder, null, null, null, null);
        }
    }
}
