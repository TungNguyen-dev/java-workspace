package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;
import java.util.List;

public record PricedOffer(Offer offer, BigDecimal finalPrice, List<AppliedDiscount> applied) {

    public PricedOffer {
        applied = applied == null ? List.of() : List.copyOf(applied);
    }

    public BigDecimal totalDiscount() {
        return applied.stream().map(AppliedDiscount::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
