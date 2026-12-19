package tungnn.tutor.java.tool.pricecompare.core.match;

import java.util.Objects;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmVerdict;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.utils.PromptUtils;

public final class LlmMatchConfirmer implements MatchConfirmer {

    private final LlmClient client;
    private final String systemPrompt = PromptUtils.load("match-offer.md");

    public LlmMatchConfirmer(LlmClient client) {
        this.client = Objects.requireNonNull(client, "client must not be null");
    }

    @Override
    public boolean confirm(ProductQuery query, String title) {
        try {
            var verdict = client.entity(
                    systemPrompt, "Sản phẩm cần tìm: " + query.searchText() + "\nTiêu đề: " + title, LlmVerdict.class);
            return verdict != null && verdict.sameProduct();
        } catch (RuntimeException e) {
            return false;
        }
    }
}
