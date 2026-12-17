package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;

public record AppliedDiscount(String label, Scope scope, BigDecimal amount) {}
