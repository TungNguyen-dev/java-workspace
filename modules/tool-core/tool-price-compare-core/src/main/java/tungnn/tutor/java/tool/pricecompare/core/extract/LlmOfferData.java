package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.math.BigDecimal;
import java.util.List;

public record LlmOfferData(
        String title, BigDecimal listPrice, BigDecimal salePrice, BigDecimal shippingFee, List<Promotion> promotions) {

    public record Promotion(
            String label, String scope, String type, BigDecimal value, BigDecimal cap, BigDecimal minOrder) {}
}
