package tungnn.tutor.java.tool.pricecompare.core.model;

import java.util.ArrayList;
import java.util.List;

public record ProductQuery(
        String rawName,
        String brand,
        String model,
        String variant,
        List<String> keywords,
        List<String> excludeKeywords,
        List<String> aliases) {

    public ProductQuery {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
        excludeKeywords = excludeKeywords == null ? List.of() : List.copyOf(excludeKeywords);
        aliases = aliases == null ? List.of() : List.copyOf(aliases);
    }

    public ProductQuery(
            String rawName,
            String brand,
            String model,
            String variant,
            List<String> keywords,
            List<String> excludeKeywords) {
        this(rawName, brand, model, variant, keywords, excludeKeywords, List.of());
    }

    public static ProductQuery raw(String rawName) {
        return new ProductQuery(rawName, null, null, null, List.of(), List.of());
    }

    public String searchText() {
        if (model == null || model.isBlank()) {
            return rawName.strip();
        }
        // The model often already carries the brand ("DJI Action 6"), and repeating it narrows the search
        var withBrand = brand != null
                && !brand.isBlank()
                && !model.toLowerCase().contains(brand.strip().toLowerCase());
        var parts = new ArrayList<String>();
        if (withBrand) {
            parts.add(brand.strip());
        }
        parts.add(model.strip());
        if (variant != null && !variant.isBlank()) {
            parts.add(variant.strip());
        }
        return String.join(" ", parts);
    }
}
