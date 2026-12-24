package tungnn.tutor.java.tool.pricecompare.core.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;

class SearchResultExtractorTest {

    @Test
    void shouldDropUrlsThatAreNotOnThePage() {
        var content = PageContentUtils.build(FixtureUtils.read("search-page.html"), "https://tiki.vn/search?q=x");
        var results = new LlmSearchResults(List.of(
                new LlmSearchResults.Item("real", "https://tiki.vn/iphone-16-pro-256gb-p1.html", null),
                new LlmSearchResults.Item("invented", "https://tiki.vn/not-on-the-page.html", new BigDecimal("1"))));
        var client = mock(LlmClient.class);
        when(client.entity(anyString(), anyString(), eq(LlmSearchResults.class)))
                .thenReturn(results);

        var candidates = new SearchResultExtractor(client)
                .extract("tiki", "iPhone 16 Pro", "https://tiki.vn/search?q=iphone", content);

        assertThat(candidates).singleElement().satisfies(c -> {
            assertThat(c.title()).isEqualTo("real");
            assertThat(c.searchUrl()).isEqualTo("https://tiki.vn/search?q=iphone");
        });
    }

    @Test
    void shouldReturnNothingWhenThePageHasNoLinks() {
        var client = mock(LlmClient.class);

        assertThat(new SearchResultExtractor(client)
                        .extract("tiki", "x", "https://tiki.vn/search?q=x", "## PAGE\nbody"))
                .isEmpty();
    }
}
