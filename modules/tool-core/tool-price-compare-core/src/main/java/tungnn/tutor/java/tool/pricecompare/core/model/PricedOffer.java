package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;
import java.util.List;

public record PricedOffer(
        Offer offer,
        BigDecimal finalPrice,
        List<AppliedDiscount> applied,
        List<String> notes,
        BigDecimal priceWithoutUserVoucher) {

    public PricedOffer {
        applied = applied == null ? List.of() : List.copyOf(applied);
        notes = notes == null ? List.of() : List.copyOf(notes);
    }

    public PricedOffer(Offer offer, BigDecimal finalPrice, List<AppliedDiscount> applied) {
        this(offer, finalPrice, applied, List.of(), null);
    }

    public BigDecimal totalDiscount() {
        return applied.stream().map(AppliedDiscount::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean usesUnverifiedVoucher() {
        return priceWithoutUserVoucher != null;
    }
}
