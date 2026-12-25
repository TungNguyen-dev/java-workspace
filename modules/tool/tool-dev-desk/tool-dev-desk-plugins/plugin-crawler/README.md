# plugin-crawler

Dev Desk plugin `crawler`, using [tool-crawler-core](../../../tool-core/tool-crawler-core/README.md).

Crawl pages at `/tools/web-crawl`: one URL per line, 1-4 browsers, optional headless. One page returns a `.md` file; several return a zip of numbered `.md` files and the failed URLs are listed in the message. It uses the crawlers of `tool-crawler-core` and its own Chrome profiles (`crawler_N`). Unless headless, the browsers open first and the run waits for **Continue**, so you can log in or prepare them. Chrome is configured with the `WEBDRIVER_*` environment of [java-selenium](../../../../java/java-infra/java-component/java-selenium/README.md). `CRAWLER_MAX_URLS` limits the number of URLs per run (default 100).
