package tungnn.tutor.java.tool.pricecompare;

import java.time.Clock;
import java.util.List;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;
import tungnn.tutor.java.tool.pricecompare.config.PriceCompareConfig;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmQueryNormalizer;
import tungnn.tutor.java.tool.pricecompare.core.extract.OfferExtractor;
import tungnn.tutor.java.tool.pricecompare.core.extract.SearchResultExtractor;
import tungnn.tutor.java.tool.pricecompare.core.match.LlmMatchConfirmer;
import tungnn.tutor.java.tool.pricecompare.core.match.OfferMatcher;
import tungnn.tutor.java.tool.pricecompare.core.pricing.PriceCalculator;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareService;

public final class PriceCompareAssembler {

    public static final String PROFILE_PREFIX = "price_compare_";

    private PriceCompareAssembler() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static WebDriverPoolConfig poolConfig(List<SearchSource> sources, int drivers, boolean headless) {
        // Shopee and Lazada block headless browsers, so a window is forced unless the caller asks for headless.
        var base = WebDriverPoolConfig.fromEnv().withMaxTotal(Math.max(1, drivers));
        var needsWindow = !headless && sources.stream().anyMatch(SearchSource::antiBot);
        return new WebDriverPoolConfig(
                base.maxTotal(),
                base.maxIdle(),
                base.minIdle(),
                base.maxWait(),
                base.testOnBorrow(),
                PROFILE_PREFIX,
                headless || (base.headless() && !needsWindow));
    }

    public static PriceCompareService service(
            WebCrawlService crawler, LlmClient llm, PriceCompareConfig config, Clock clock) {
        return new PriceCompareService(
                crawler,
                new LlmQueryNormalizer(llm),
                new SearchResultExtractor(llm),
                new OfferExtractor(llm, clock),
                new OfferMatcher(config.matchThreshold(), new LlmMatchConfirmer(llm)),
                new PriceCalculator(config.vouchers()),
                config.sources(),
                config.top(),
                clock);
    }

    public static List<SearchSource> selectSources(PriceCompareConfig config, List<String> names) {
        if (names == null || names.isEmpty()) {
            return config.sources();
        }
        var selected = config.sources().stream()
                .filter(source -> names.stream().anyMatch(source::matches))
                .toList();
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("No configured source matches: " + names);
        }
        return selected;
    }
}
