package tungnn.tutor.java.tool.pricecompare.core.crawl;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.testing.FixtureUtils;

class PageContentUtilsTest {

    @Test
    void shouldKeepJsonLdThatMarkdownConversionWouldDrop() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), "https://tiki.vn/p1");

        var structured = PageContentUtils.section(content, PageContentUtils.STRUCTURED);

        assertThat(structured).contains("JSONLD: ").contains("26990000").contains("META og:price:currency=VND");
        assertThat(PageContentUtils.section(content, PageContentUtils.PAGE)).doesNotContain("@context");
    }

    @Test
    void shouldListAbsoluteLinksAndUnwrapSearchEngineRedirects() {
        var content = PageContentUtils.build(FixtureUtils.read("search-page.html"), "https://tiki.vn/search?q=x");

        var links = PageContentUtils.section(content, PageContentUtils.LINKS);

        assertThat(links)
                .contains("https://tiki.vn/iphone-16-pro-256gb-p1.html")
                .contains("https://shop.example.vn/iphone-16-pro-256gb")
                .doesNotContain("duckduckgo.com/l/")
                .doesNotContain("| https://tiki.vn/ngan");
    }

    @Test
    void shouldReturnEmptyForMissingSection() {
        assertThat(PageContentUtils.section("nothing here", PageContentUtils.LINKS))
                .isEmpty();
    }
}
