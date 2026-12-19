package tungnn.tutor.java.tool.hub.plugin.pricecompare;

import java.time.Clock;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.selenium.pool.WebDriverPoolUtils;
import tungnn.tutor.java.tool.crawler.service.DefaultWebCrawlService;
import tungnn.tutor.java.tool.pricecompare.PriceCompareAssembler;
import tungnn.tutor.java.tool.pricecompare.config.PriceCompareConfig;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PriceCrawlerRegistry;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareService;

final class RealPriceCompareSession implements PriceCompareSession {

    private final GenericWebDriverPool pool;
    private final DefaultWebCrawlService crawler;
    private final PriceCompareService service;
    private final boolean needsLogin;

    RealPriceCompareSession(PriceCompareConfig config, LlmClient llm, int drivers, boolean headless) {
        WebDriverPoolConfig poolConfig = PriceCompareAssembler.poolConfig(config.sources(), drivers, headless);
        this.needsLogin = !poolConfig.headless() && config.sources().stream().anyMatch(SearchSource::antiBot);
        this.pool = new GenericWebDriverPool(poolConfig);
        this.crawler = new DefaultWebCrawlService(
                pool, PriceCrawlerRegistry.create(config.sources()), DefaultWebCrawlService.Options.defaults());
        this.service = PriceCompareAssembler.service(crawler, llm, config, Clock.systemDefaultZone());
    }

    @Override
    public int openBrowsers() {
        return !needsLogin ? 0 : WebDriverPoolUtils.openBrowsers(pool, pool.size());
    }

    @Override
    public PriceCompareResult compare(String product) {
        return service.compare(product);
    }

    @Override
    public void close() {
        try {
            crawler.close();
        } finally {
            pool.close();
        }
    }
}
