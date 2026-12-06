# plugin-crawler

Dev Desk plugin `crawler`, using [tool-crawler-core](../../../java-tool/tool-crawler-core/README.md).

Crawl pages at `/tools/web-crawl`: one URL per line, 1-4 browsers, optional headless. One page returns a `.md` file; several return a zip of numbered `.md` files and the failed URLs are listed in the message. It uses the crawlers of `tool-crawler-core` and its own Chrome profiles (`crawler_N`), so it can run while Browser Setup holds `profile_N` windows. Chrome needs the same `WEBDRIVER_*` environment as Browser Setup. `CRAWLER_MAX_URLS` limits the number of URLs per run.
