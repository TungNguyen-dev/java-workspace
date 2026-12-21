package tungnn.tutor.java.tool.pricecompare.core.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchSourceTest {

    @Test
    void shouldLowerCaseTheHostFragmentSoMatchingIsCaseInsensitive() {
        var source = new SearchSource("shopee", "https://shopee.vn/search?keyword={q}", " Shopee.VN ", true);

        assertThat(source.hostFragment()).isEqualTo("shopee.vn");
    }

    @Test
    void shouldEncodeTheQuery() {
        var source = new SearchSource("tiki", "https://tiki.vn/search?q={q}", "tiki.vn", false);

        assertThat(source.searchUrl("iPhone 16")).isEqualTo("https://tiki.vn/search?q=iPhone+16");
    }
}
