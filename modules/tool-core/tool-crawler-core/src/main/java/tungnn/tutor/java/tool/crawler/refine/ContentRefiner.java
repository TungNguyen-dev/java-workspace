package tungnn.tutor.java.tool.crawler.refine;

import tungnn.tutor.java.tool.crawler.core.WebCrawler;

public interface ContentRefiner {

    WebCrawler.Result.Success refine(WebCrawler.Result.Success success);
}
