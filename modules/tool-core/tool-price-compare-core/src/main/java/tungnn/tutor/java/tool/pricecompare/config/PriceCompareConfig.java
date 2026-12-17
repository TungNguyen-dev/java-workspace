package tungnn.tutor.java.tool.pricecompare.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.jackson.JsonMapperUtils;
import tungnn.tutor.java.jackson.JsonUtils;
import tungnn.tutor.java.tool.pricecompare.core.model.Promotion;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSources;

public record PriceCompareConfig(
        List<Promotion> vouchers, List<SearchSource> sources, Integer top, Double matchThreshold) {

    public static final String CONFIG_ENV = "PRICE_COMPARE_CONFIG";
    public static final int DEFAULT_TOP = 3;
    public static final double DEFAULT_MATCH_THRESHOLD = 0.7;

    public PriceCompareConfig {
        vouchers = vouchers == null ? List.of() : List.copyOf(vouchers);
        sources = sources == null || sources.isEmpty() ? SearchSources.defaults() : List.copyOf(sources);
        top = top == null || top < 1 ? DEFAULT_TOP : top;
        matchThreshold = matchThreshold == null ? DEFAULT_MATCH_THRESHOLD : matchThreshold;
    }

    public static PriceCompareConfig defaults() {
        return new PriceCompareConfig(null, null, null, null);
    }

    public static PriceCompareConfig load(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Config file not found: " + file);
        }
        return JsonUtils.readFromFile(JsonMapperUtils.createJsonMapper(), file, PriceCompareConfig.class);
    }

    public static PriceCompareConfig parse(String json) {
        return JsonUtils.fromJson(JsonMapperUtils.createJsonMapper(), json, PriceCompareConfig.class);
    }

    public static PriceCompareConfig fromEnv(UnaryOperator<String> env) {
        var path = env.apply(CONFIG_ENV);
        return path == null || path.isBlank() ? defaults() : load(Path.of(path.strip()));
    }

    public PriceCompareConfig withSources(List<SearchSource> selected) {
        return new PriceCompareConfig(vouchers, selected, top, matchThreshold);
    }

    public PriceCompareConfig withTop(int newTop) {
        return new PriceCompareConfig(vouchers, sources, newTop, matchThreshold);
    }

    public PriceCompareConfig withVouchers(List<Promotion> newVouchers) {
        return new PriceCompareConfig(newVouchers, sources, top, matchThreshold);
    }
}
