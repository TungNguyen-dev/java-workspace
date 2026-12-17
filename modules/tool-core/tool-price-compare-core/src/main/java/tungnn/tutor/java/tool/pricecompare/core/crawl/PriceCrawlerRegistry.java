package tungnn.tutor.java.tool.pricecompare.core.crawl;

import java.util.List;
import java.util.Locale;
import tungnn.tutor.java.tool.crawler.core.WebCrawlerRegistry;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;

public final class PriceCrawlerRegistry {

    private static final int ANTI_BOT_CONCURRENCY = 1;
    private static final int SHOP_CONCURRENCY = 2;
    private static final int GENERIC_CONCURRENCY = 3;

    private PriceCrawlerRegistry() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static WebCrawlerRegistry create(List<SearchSource> sources) {
        var specs = sources.stream()
                .filter(source -> !source.isGeneric())
                .map(source -> new WebCrawlerRegistry.Spec(
                        source.name(),
                        request -> request.url() != null
                                && request.url().toLowerCase(Locale.ROOT).contains(source.hostFragment()),
                        PriceWebCrawler::new,
                        source.antiBot() ? ANTI_BOT_CONCURRENCY : SHOP_CONCURRENCY))
                .toList();
        var fallback = new WebCrawlerRegistry.Spec("generic", _ -> true, PriceWebCrawler::new, GENERIC_CONCURRENCY);
        return new WebCrawlerRegistry(specs, fallback);
    }
}
