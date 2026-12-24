package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record Promotion(
        String label,
        String source,
        Scope scope,
        DiscountType type,
        BigDecimal value,
        BigDecimal cap,
        BigDecimal minOrder,
        LocalDate expires,
        String code,
        String conditions,
        Boolean stackable) {

    public Promotion {
        Objects.requireNonNull(scope, "scope must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(value, "value must not be null");
        if (value.signum() <= 0) {
            throw new IllegalArgumentException("value must be positive: " + value);
        }
        if (type == DiscountType.PERCENT && value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("percent must not exceed 100: " + value);
        }
    }

    public Promotion(
            String label,
            String source,
            Scope scope,
            DiscountType type,
            BigDecimal value,
            BigDecimal cap,
            BigDecimal minOrder,
            LocalDate expires) {
        this(label, source, scope, type, value, cap, minOrder, expires, null, null, null);
    }

    public boolean appliesTo(String offerSource, LocalDate today) {
        var sourceMatches = source == null || source.isBlank() || source.equalsIgnoreCase(offerSource);
        var alive = expires == null || !today.isAfter(expires);
        return sourceMatches && alive;
    }

    public boolean isStackable() {
        return Boolean.TRUE.equals(stackable);
    }
}
