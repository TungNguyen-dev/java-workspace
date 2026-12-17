package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.math.BigDecimal;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.jackson.JsonMapperUtils;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;
import tungnn.tutor.java.tool.pricecompare.utils.AmountUtils;

public final class StructuredPriceParser {

    public record Parsed(String title, BigDecimal salePrice, BigDecimal listPrice) {}

    private static final JsonMapper MAPPER = JsonMapperUtils.createJsonMapper();

    private StructuredPriceParser() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static Optional<Parsed> parse(String content) {
        var structured = PageContentUtils.section(content, PageContentUtils.STRUCTURED);
        for (var line : structured.split("\n")) {
            if (line.startsWith(PageContentUtils.JSON_LD_PREFIX)) {
                var parsed = fromJsonLd(line.substring(PageContentUtils.JSON_LD_PREFIX.length()));
                if (parsed.isPresent()) {
                    return parsed;
                }
            }
        }
        return fromMeta(structured);
    }

    private static Optional<Parsed> fromJsonLd(String json) {
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        return findProduct(root).flatMap(StructuredPriceParser::fromProduct);
    }

    private static Optional<JsonNode> findProduct(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return Optional.empty();
        }
        if (node.isArray()) {
            for (var child : node) {
                var found = findProduct(child);
                if (found.isPresent()) {
                    return found;
                }
            }
            return Optional.empty();
        }
        if (isProduct(node.path("@type"))) {
            return Optional.of(node);
        }
        return findProduct(node.path("@graph"));
    }

    private static boolean isProduct(JsonNode type) {
        if (type.isArray()) {
            for (var child : type) {
                if ("Product".equals(child.asString())) {
                    return true;
                }
            }
            return false;
        }
        return "Product".equals(type.asString());
    }

    private static Optional<Parsed> fromProduct(JsonNode product) {
        var offers = product.path("offers");
        var offer = offers.isArray() ? offers.path(0) : offers;
        var sale = amount(offer.path("price"));
        if (sale == null) {
            sale = amount(offer.path("lowPrice"));
        }
        if (sale == null) {
            return Optional.empty();
        }
        var list = amount(offer.path("highPrice"));
        if (list != null && list.compareTo(sale) <= 0) {
            list = null;
        }
        var name = product.path("name");
        return Optional.of(new Parsed(name.isMissingNode() ? null : name.asString(), sale, list));
    }

    private static Optional<Parsed> fromMeta(String structured) {
        BigDecimal sale = null;
        BigDecimal list = null;
        for (var line : structured.split("\n")) {
            if (line.startsWith(PageContentUtils.META_PREFIX + "product:price:amount=")
                    || line.startsWith(PageContentUtils.META_PREFIX + "og:price:amount=")) {
                sale = sale != null
                        ? sale
                        : AmountUtils.parse(line.substring(line.indexOf('=') + 1))
                                .orElse(null);
            } else if (line.startsWith(PageContentUtils.META_PREFIX + "product:sale_price:amount=")) {
                sale = AmountUtils.parse(line.substring(line.indexOf('=') + 1)).orElse(sale);
            } else if (line.startsWith(PageContentUtils.META_PREFIX + "product:original_price:amount=")) {
                list = AmountUtils.parse(line.substring(line.indexOf('=') + 1)).orElse(null);
            }
        }
        if (sale == null) {
            return Optional.empty();
        }
        return Optional.of(new Parsed(null, sale, list != null && list.compareTo(sale) > 0 ? list : null));
    }

    private static BigDecimal amount(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        // A JSON number must not go through its text form: 15990000.0 is written as 1.599E7
        var value = node.isNumber()
                ? node.decimalValue()
                : AmountUtils.parse(node.asString()).orElse(null);
        return value != null && value.signum() > 0 ? value : null;
    }
}
