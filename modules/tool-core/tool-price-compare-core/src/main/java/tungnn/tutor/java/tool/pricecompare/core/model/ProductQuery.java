package tungnn.tutor.java.tool.pricecompare.core.model;

import java.util.List;

public record ProductQuery(
        String rawName,
        String brand,
        String model,
        String variant,
        List<String> keywords,
        List<String> excludeKeywords) {

    public ProductQuery {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
        excludeKeywords = excludeKeywords == null ? List.of() : List.copyOf(excludeKeywords);
    }

    public static ProductQuery raw(String rawName) {
        return new ProductQuery(rawName, null, null, null, List.of(), List.of());
    }

    public String searchText() {
        var structured = java.util.stream.Stream.of(brand, model, variant)
                .filter(part -> part != null && !part.isBlank())
                .map(String::strip)
                .toList();
        return model == null || model.isBlank() ? rawName.strip() : String.join(" ", structured);
    }
}
