package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.utils.PromptUtils;

public final class LlmQueryNormalizer {

    private static final System.Logger LOGGER = System.getLogger(LlmQueryNormalizer.class.getName());

    private static final int MAX_ALIASES = 2;

    private final LlmClient client;
    private final String systemPrompt = PromptUtils.load("normalize-query.md");

    public LlmQueryNormalizer(LlmClient client) {
        this.client = Objects.requireNonNull(client, "client must not be null");
    }

    public ProductQuery normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name must not be blank");
        }
        try {
            var parsed = client.entity(systemPrompt, name.strip(), LlmQuery.class);
            if (parsed == null || parsed.model() == null || parsed.model().isBlank()) {
                return ProductQuery.raw(name.strip());
            }
            var query = new ProductQuery(
                    name.strip(),
                    parsed.brand(),
                    parsed.model(),
                    parsed.variant(),
                    parsed.keywords(),
                    parsed.excludeKeywords());
            return new ProductQuery(
                    query.rawName(),
                    query.brand(),
                    query.model(),
                    query.variant(),
                    query.keywords(),
                    query.excludeKeywords(),
                    usableAliases(parsed.aliases(), query.searchText()));
        } catch (RuntimeException e) {
            LOGGER.log(System.Logger.Level.WARNING, "Query normalization failed, using the raw name: " + name, e);
            return ProductQuery.raw(name.strip());
        }
    }

    private static List<String> usableAliases(List<String> aliases, String searchText) {
        if (aliases == null) {
            return List.of();
        }
        return aliases.stream()
                .filter(alias -> alias != null && !alias.isBlank())
                .map(String::strip)
                .filter(alias -> !alias.equalsIgnoreCase(searchText))
                .distinct()
                .limit(MAX_ALIASES)
                .toList();
    }
}
