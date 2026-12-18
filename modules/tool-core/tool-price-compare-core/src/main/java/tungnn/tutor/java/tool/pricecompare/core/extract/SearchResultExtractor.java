package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;
import tungnn.tutor.java.tool.pricecompare.core.model.Candidate;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.utils.PromptUtils;
import tungnn.tutor.java.tool.pricecompare.utils.TitleUtils;

public final class SearchResultExtractor {

    private final LlmClient client;
    private final String systemPrompt = PromptUtils.load("extract-search-results.md");

    public SearchResultExtractor(LlmClient client) {
        this.client = Objects.requireNonNull(client, "client must not be null");
    }

    public List<Candidate> extract(String source, ProductQuery query, String content) {
        return extract(source, query, content, query.searchText());
    }

    public List<Candidate> extract(String source, ProductQuery query, String content, String searchText) {
        var links = PageContentUtils.section(content, PageContentUtils.LINKS);
        if (links.isBlank()) {
            return List.of();
        }
        var user = "Sản phẩm cần tìm: " + searchText + "\n\nDanh sách liên kết (tiêu đề | url):\n" + links;
        var parsed = client.chat(systemPrompt, user, LlmSearchResults.class);
        if (parsed == null || parsed.results() == null) {
            return List.of();
        }
        var guard = new PriceGuard(links);
        var candidates = new ArrayList<Candidate>();
        for (var item : parsed.results()) {
            // A url the model made up is dropped: only links that really exist on the crawled page count.
            if (item.url() == null || !guard.containsText(item.url())) {
                continue;
            }
            var price = guard.isPresent(item.price()) ? item.price() : null;
            candidates.add(new Candidate(source, TitleUtils.productName(item.title()), item.url(), price));
        }
        return candidates;
    }
}
