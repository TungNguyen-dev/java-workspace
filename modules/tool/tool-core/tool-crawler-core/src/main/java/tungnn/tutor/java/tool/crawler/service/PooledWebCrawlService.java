package tungnn.tutor.java.tool.crawler.service;

import java.util.List;
import tungnn.tutor.java.selenium.pool.GenericWebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolConfig;
import tungnn.tutor.java.selenium.pool.WebDriverPoolUtils;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.core.WebCrawlerRegistry;

public final class PooledWebCrawlService implements BrowserCrawlService {

    private final WebCrawlService delegate;
    private final WebDriverPool pool;

    private final boolean headless;

    PooledWebCrawlService(WebCrawlService delegate, WebDriverPool pool, boolean headless) {
        this.delegate = delegate;
        this.pool = pool;
        this.headless = headless;
    }

    public static PooledWebCrawlService open(int drivers, boolean headless, String profilePrefix) {
        var base = WebDriverPoolConfig.fromEnv().withMaxTotal(drivers);
        // A dedicated profile prefix keeps these browsers apart from other users of the default profiles
        var config = new WebDriverPoolConfig(
                base.maxTotal(),
                base.maxIdle(),
                base.minIdle(),
                base.maxWait(),
                base.testOnBorrow(),
                profilePrefix,
                headless || base.headless());
        var pool = new GenericWebDriverPool(config);
        return new PooledWebCrawlService(
                new DefaultWebCrawlService(
                        pool, WebCrawlerRegistry.defaults(), DefaultWebCrawlService.Options.defaults()),
                pool,
                config.headless());
    }

    @Override
    public int openBrowsers() {
        return headless ? 0 : WebDriverPoolUtils.openBrowsers(pool, pool.size());
    }

    @Override
    public WebCrawler.Result crawl(WebCrawler.Request request) {
        return delegate.crawl(request);
    }

    @Override
    public List<WebCrawler.Result> crawlAll(List<? extends WebCrawler.Request> requests) {
        return delegate.crawlAll(requests);
    }

    @Override
    public void close() {
        try {
            delegate.close();
        } finally {
            pool.close();
        }
    }
}
