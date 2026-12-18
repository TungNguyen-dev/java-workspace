package tungnn.tutor.java.tool.pricecompare.core.model;

import java.math.BigDecimal;

public record Candidate(String source, String title, String url, BigDecimal price, String searchUrl) {}
