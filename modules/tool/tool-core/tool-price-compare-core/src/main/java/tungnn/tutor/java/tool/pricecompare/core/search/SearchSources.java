package tungnn.tutor.java.tool.pricecompare.core.search;

import java.util.List;

public final class SearchSources {

    private SearchSources() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static List<SearchSource> defaults() {
        return List.of(
                new SearchSource("tiki", "https://tiki.vn/search?q={q}", "tiki.vn", false),
                new SearchSource("tgdd", "https://www.thegioididong.com/tim-kiem?key={q}", "thegioididong.com", false),
                new SearchSource(
                        "cellphones",
                        "https://cellphones.com.vn/catalogsearch/result?q={q}",
                        "cellphones.com.vn",
                        false),
                new SearchSource("fptshop", "https://fptshop.com.vn/tim-kiem/{q}", "fptshop.com.vn", false),
                new SearchSource("shopee", "https://shopee.vn/search?keyword={q}", "shopee.vn", true, true),
                new SearchSource("lazada", "https://www.lazada.vn/catalog/?q={q}", "lazada.vn", true, true),
                new SearchSource(
                        "dienmayxanh", "https://www.dienmayxanh.com/tim-kiem?key={q}", "dienmayxanh.com", false),
                new SearchSource(
                        "hoanghamobile", "https://hoanghamobile.com/tim-kiem?q={q}", "hoanghamobile.com", false),
                new SearchSource("didongviet", "https://didongviet.vn/search?q={q}", "didongviet.vn", false),
                new SearchSource("web", "https://html.duckduckgo.com/html/?q={q}", null, false));
    }
}
