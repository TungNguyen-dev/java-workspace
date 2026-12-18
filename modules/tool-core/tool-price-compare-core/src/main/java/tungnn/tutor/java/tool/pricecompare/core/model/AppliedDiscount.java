package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;

public record AppliedDiscount(String label, Scope scope, BigDecimal amount, Promotion promotion, boolean userVoucher) {

    public AppliedDiscount(String label, Scope scope, BigDecimal amount) {
        this(label, scope, amount, null, false);
    }

    public String code() {
        return promotion == null ? null : promotion.code();
    }
}
