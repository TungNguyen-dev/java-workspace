package tungnn.tutor.java.tool.hub.plugin.crawler;

import java.util.List;
import tungnn.tutor.java.selenium.pool.WebDriverPool;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;

final class PooledWebCrawlService implements WebCrawlService {

    private final WebCrawlService delegate;
    private final WebDriverPool pool;

    PooledWebCrawlService(WebCrawlService delegate, WebDriverPool pool) {
        this.delegate = delegate;
        this.pool = pool;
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
