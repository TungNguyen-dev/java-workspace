package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.util.List;

public record LlmQuery(
        String brand,
        String model,
        String variant,
        List<String> keywords,
        List<String> excludeKeywords,
        List<String> aliases) {

    public LlmQuery(String brand, String model, String variant, List<String> keywords, List<String> excludeKeywords) {
        this(brand, model, variant, keywords, excludeKeywords, null);
    }
}
