package tungnn.tutor.java.tool.crawler.output;

import tungnn.tutor.java.tool.crawler.core.WebCrawler;

public interface CrawlResultWriter {

    String write(WebCrawler.Result.Success success);
}
