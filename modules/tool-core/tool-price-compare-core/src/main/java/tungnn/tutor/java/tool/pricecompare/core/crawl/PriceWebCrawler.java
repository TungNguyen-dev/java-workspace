package tungnn.tutor.java.tool.pricecompare.core.crawl;

import java.time.Duration;
import java.util.Objects;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import tungnn.tutor.java.selenium.browser.NavigationUtils;
import tungnn.tutor.java.selenium.browser.ScriptUtils;
import tungnn.tutor.java.selenium.wait.Waits;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

public final class PriceWebCrawler implements WebCrawler {

    private static final System.Logger LOGGER = System.getLogger(PriceWebCrawler.class.getName());
    private static final Duration LOAD_TIMEOUT = Duration.ofSeconds(45);
    private static final Duration RENDER_TIMEOUT = Duration.ofSeconds(10);
    private static final int MIN_RENDERED = 20;

    private final WebDriver driver;

    public PriceWebCrawler(WebDriver driver) {
        this.driver = Objects.requireNonNull(driver, "driver must not be null");
    }

    private void waitForRenderedContent() {
        // Shop pages hydrate their listing and price after readyState is complete, so give them a short window.
        try {
            Waits.newWait(driver, RENDER_TIMEOUT).until(d -> isRendered());
        } catch (TimeoutException e) {
            LOGGER.log(System.Logger.Level.DEBUG, "Page did not look rendered in time, using it as it is");
        }
    }

    private boolean isRendered() {
        var script = "return document.querySelectorAll('script[type=\"application/ld+json\"]').length"
                + " + document.querySelectorAll('a[href]').length";
        return ScriptUtils.executeScript(driver, script) instanceof Number count && count.intValue() >= MIN_RENDERED;
    }

    @Override
    public Result crawl(Request request) {
        var url = request.url();
        try {
            NavigationUtils.navigateTo(driver, url);
            Waits.newWait(driver, LOAD_TIMEOUT)
                    .until(d -> Objects.equals(ScriptUtils.executeScript(d, "return document.readyState"), "complete"));
            waitForRenderedContent();
            var content = PageContentUtils.build(driver.getPageSource(), driver.getCurrentUrl());
            LOGGER.log(System.Logger.Level.INFO, "Crawled price page: " + url);
            return new Result.Success(url, driver.getTitle(), content);
        } catch (Exception e) {
            LOGGER.log(System.Logger.Level.ERROR, "Failed to crawl price page: " + url, e);
            return new Result.Failure(url, e);
        }
    }
}
