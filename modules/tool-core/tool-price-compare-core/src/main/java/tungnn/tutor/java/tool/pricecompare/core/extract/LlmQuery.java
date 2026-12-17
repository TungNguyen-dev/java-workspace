package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.util.List;

public record LlmQuery(
        String brand, String model, String variant, List<String> keywords, List<String> excludeKeywords) {}
