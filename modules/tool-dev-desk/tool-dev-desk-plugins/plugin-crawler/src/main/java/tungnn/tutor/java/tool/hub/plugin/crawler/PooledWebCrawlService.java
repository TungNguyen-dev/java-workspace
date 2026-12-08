package tungnn.tutor.java.tool.hub.plugin.crawler;

import java.util.List;
import tungnn.tutor.java.selenium.pool.WebDriverPool;
import tungnn.tutor.java.selenium.pool.WebDriverPoolUtils;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;

final class PooledWebCrawlService implements BrowserCrawlService {

    private final WebCrawlService delegate;
    private final WebDriverPool pool;

    private final boolean headless;

    PooledWebCrawlService(WebCrawlService delegate, WebDriverPool pool, boolean headless) {
        this.delegate = delegate;
        this.pool = pool;
        this.headless = headless;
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
