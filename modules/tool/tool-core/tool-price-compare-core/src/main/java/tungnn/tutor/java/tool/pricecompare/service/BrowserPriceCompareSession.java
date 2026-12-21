package tungnn.tutor.java.tool.pricecompare.service;

import java.time.Clock;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.selenium.pool.WebDriverPoolUtils;
import tungnn.tutor.java.tool.crawler.service.DefaultWebCrawlService;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.pricecompare.PriceCompareAssembler;
import tungnn.tutor.java.tool.pricecompare.config.PriceCompareConfig;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PriceCrawlerRegistry;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;

public final class BrowserPriceCompareSession implements PriceCompareSession {

    private final GenericWebDriverPool pool;
    private final DefaultWebCrawlService crawler;
    private final PriceCompareService service;
    private final boolean needsLogin;

    public static BrowserPriceCompareSession open(
            PriceCompareConfig config, LlmChoice choice, UnaryOperator<String> env, int drivers, boolean headless) {
        var llm = LlmClientUtils.create(choice.toSettings(), env);
        return new BrowserPriceCompareSession(config, llm, drivers, headless);
    }

    private BrowserPriceCompareSession(PriceCompareConfig config, LlmClient llm, int drivers, boolean headless) {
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
