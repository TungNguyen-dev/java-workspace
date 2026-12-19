package tungnn.tutor.java.tool.pricecompare.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmOfferData;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmQuery;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmQueryNormalizer;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmSearchResults;
import tungnn.tutor.java.tool.pricecompare.core.extract.OfferExtractor;
import tungnn.tutor.java.tool.pricecompare.core.extract.SearchResultExtractor;
import tungnn.tutor.java.tool.pricecompare.core.match.OfferMatcher;
import tungnn.tutor.java.tool.pricecompare.core.model.DiscountType;
import tungnn.tutor.java.tool.pricecompare.core.model.Promotion;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;
import tungnn.tutor.java.tool.pricecompare.core.model.SourceType;
import tungnn.tutor.java.tool.pricecompare.core.pricing.PriceCalculator;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;

class PriceCompareServiceTest {

    private static final String PRODUCT_URL = "https://tiki.vn/iphone-16-pro-256gb-p1.html";

    private final SearchSource tiki = new SearchSource("tiki", "https://tiki.vn/search?q={q}", "tiki.vn", false);
    private final SearchSource tgdd =
            new SearchSource("tgdd", "https://www.thegioididong.com/tim-kiem?key={q}", "thegioididong.com", false);

    @Test
    void shouldPriceTheMatchingOfferAndKeepGoingWhenOneSourceFails() {
        var pages = Map.of(
                tiki.searchUrl("Apple iPhone 16 Pro 256GB"),
                success(
                        tiki.searchUrl("Apple iPhone 16 Pro 256GB"),
                        FixtureUtils.read("search-page.html"),
                        "https://tiki.vn/search"),
                PRODUCT_URL,
                success(PRODUCT_URL, FixtureUtils.read("product-jsonld.html"), PRODUCT_URL));

        var result = service(pages, List.of(tiki, tgdd)).compare("iphone 16 pro 256");

        assertThat(result.offers()).singleElement().satisfies(priced -> {
            assertThat(priced.offer().source()).isEqualTo("tiki");
            assertThat(priced.offer().sourceType()).isEqualTo(SourceType.SHOP);
            assertThat(priced.offer().searchUrl()).isEqualTo(tiki.searchUrl("Apple iPhone 16 Pro 256GB"));
            // 26,990,000 sale - 100,000 card voucher
            assertThat(priced.finalPrice()).isEqualByComparingTo("26890000");
        });
        assertThat(result.failures()).anyMatch(f -> f.startsWith("tgdd: search failed"));
        assertThat(result.otherVariants()).extracting(c -> c.title()).anyMatch(t -> t.contains("512GB"));
    }

    @Test
    void shouldKeepACandidateTheModelConfirmedAfterTheRecheck() {
        var searchUrl = tiki.searchUrl("Apple iPhone 16 Pro 256GB");
        var ambiguousUrl = "https://tiki.vn/iphone-16-pro-titan-p9.html";
        var pages = Map.of(
                searchUrl,
                success(
                        searchUrl,
                        "<a href='" + ambiguousUrl + "'>iPhone 16 Pro Titan chinh hang</a>",
                        "https://tiki.vn/search"),
                ambiguousUrl,
                success(ambiguousUrl, FixtureUtils.read("product-ambiguous.html"), ambiguousUrl));
        var choice = new LlmSearchResults.Item("iPhone 16 Pro Titan", ambiguousUrl, null);

        var result = service(pages, List.of(tiki), new OfferMatcher(0.7, (q, title) -> true), choice)
                .compare("iphone 16 pro 256");

        assertThat(result.offers()).singleElement().satisfies(priced -> {
            assertThat(priced.offer().matchReason()).contains("confirmed by the model");
            assertThat(priced.offer().salePrice()).isEqualByComparingTo("26500000");
        });
    }

    @Test
    void shouldNameWebResultsAfterTheConfiguredShopSoVouchersApply() {
        var web = new SearchSource("web", "https://html.duckduckgo.com/html/?q={q}", null, false);
        var searchUrl = web.searchUrl("Apple iPhone 16 Pro 256GB");
        var pages = Map.of(
                searchUrl,
                success(searchUrl, FixtureUtils.read("search-page.html"), "https://tiki.vn/search"),
                PRODUCT_URL,
                success(PRODUCT_URL, FixtureUtils.read("product-jsonld.html"), PRODUCT_URL));

        var result = service(pages, List.of(web, tiki)).compare("iphone 16 pro 256");

        assertThat(result.offers()).extracting(p -> p.offer().source()).containsOnly("tiki");
    }

    @Test
    void shouldReportWhenNothingMatches() {
        var result = service(Map.of(), List.of(tiki)).compare("iphone 16 pro 256");

        assertThat(result.offers()).isEmpty();
        assertThat(result.failures()).isNotEmpty();
    }

    @Test
    void shouldSearchAgainWithAnAliasWhenTheFirstNameFindsNothing() {
        var alias = "iPhone 16 Pro 256GB";
        var pages = Map.of(
                tiki.searchUrl("Apple iPhone 16 Pro 256GB"),
                success(tiki.searchUrl("Apple iPhone 16 Pro 256GB"), "<p>nothing here</p>", "https://tiki.vn/search"),
                tiki.searchUrl(alias),
                success(tiki.searchUrl(alias), FixtureUtils.read("search-page.html"), "https://tiki.vn/search"),
                PRODUCT_URL,
                success(PRODUCT_URL, FixtureUtils.read("product-jsonld.html"), PRODUCT_URL));
        var query = new LlmQuery("Apple", "iPhone 16 Pro", "256GB", List.of(), List.of(), List.of(alias));
        var item = new LlmSearchResults.Item("iPhone 16 Pro 256GB Chinh Hang VN/A", PRODUCT_URL, null);

        var result = service(
                        pages,
                        List.of(tiki),
                        new OfferMatcher(0.7, null),
                        query,
                        user -> user.contains(alias + "\n") ? new LlmSearchResults(List.of(item)) : null,
                        null)
                .compare("iphone 16 pro 256");

        assertThat(result.offers()).singleElement().satisfies(priced -> {
            assertThat(priced.offer().source()).isEqualTo("tiki");
            assertThat(priced.offer().searchUrl()).isEqualTo(tiki.searchUrl(alias));
            assertThat(priced.finalPrice()).isEqualByComparingTo("26890000");
        });
        assertThat(result.failures()).noneMatch(f -> f.contains("no matching product found"));
    }

    @Test
    void shouldReportNoMatchOnlyAfterEveryAliasRoundFailed() {
        var query = new LlmQuery("Apple", "iPhone 16 Pro", "256GB", List.of(), List.of(), List.of("alias one"));
        var empty = success("https://x", "<p>nothing here</p>", "https://tiki.vn/search");
        var pages = Map.of(tiki.searchUrl("Apple iPhone 16 Pro 256GB"), empty, tiki.searchUrl("alias one"), empty);

        var result = service(pages, List.of(tiki), new OfferMatcher(0.7, null), query, user -> null, null)
                .compare("iphone 16 pro 256");

        assertThat(result.failures()).containsExactly("tiki: no matching product found");
    }

    @Test
    void shouldKeepALinkWhoseProductPageCannotBeCrawledAsUnpriced() {
        var searchUrl = tiki.searchUrl("Apple iPhone 16 Pro 256GB");
        var pages =
                Map.of(searchUrl, success(searchUrl, FixtureUtils.read("search-page.html"), "https://tiki.vn/search"));

        var result = service(pages, List.of(tiki)).compare("iphone 16 pro 256");

        assertThat(result.offers()).isEmpty();
        assertThat(result.unpriced()).singleElement().satisfies(link -> {
            assertThat(link.url()).isEqualTo(PRODUCT_URL);
            assertThat(link.reason()).contains("crawl failed");
            assertThat(link.searchUrl()).isEqualTo(searchUrl);
        });
        assertThat(result.failures()).noneMatch(f -> f.contains(PRODUCT_URL));
    }

    @Test
    void shouldMoveAModelConfirmedCandidateToOtherVariantsWhenThePageTitleIsAHigherTier() {
        var searchUrl = tiki.searchUrl("Apple iPhone 16 Pro 256GB");
        var url = "https://tiki.vn/iphone-16-pro-titan-p9.html";
        var pages = Map.of(
                searchUrl,
                success(
                        searchUrl,
                        "<a href='" + url + "'>iPhone 16 Pro Titan chinh hang</a>",
                        "https://tiki.vn/search"),
                url,
                success(url, "<html><body><p>Gia ban 33.990.000 d</p></body></html>", url));
        var item = new LlmSearchResults.Item("iPhone 16 Pro Titan", url, null);
        var offerData =
                new LlmOfferData("iPhone 16 Pro Max Titan 256GB", null, new BigDecimal("33990000"), null, List.of());

        var result = service(
                        pages,
                        List.of(tiki),
                        new OfferMatcher(0.7, (q, title) -> true),
                        new LlmQuery("Apple", "iPhone 16 Pro", "256GB", List.of(), List.of()),
                        user -> new LlmSearchResults(List.of(item)),
                        offerData)
                .compare("iphone 16 pro 256");

        assertThat(result.offers()).isEmpty();
        assertThat(result.rejected()).isEmpty();
        assertThat(result.otherVariants()).singleElement().satisfies(candidate -> {
            assertThat(candidate.title()).contains("Pro Max");
            assertThat(candidate.price()).isEqualByComparingTo("33990000");
            assertThat(candidate.searchUrl()).isEqualTo(searchUrl);
        });
    }

    @Test
    void shouldTypeAWebResultByTheShopItPointsTo() {
        var web = new SearchSource("web", "https://html.duckduckgo.com/html/?q={q}", null, false);
        var shopee = new SearchSource("shopee", "https://shopee.vn/search?keyword={q}", "shopee.vn", true, true);
        var searchUrl = web.searchUrl("Apple iPhone 16 Pro 256GB");
        var url = "https://shopee.vn/iphone-16-pro-256gb-i.1.2";
        var pages = Map.of(
                searchUrl,
                success(
                        searchUrl,
                        "<a href='" + url + "'>iPhone 16 Pro 256GB Chinh Hang</a>",
                        "https://duckduckgo.com"),
                url,
                success(url, FixtureUtils.read("product-jsonld.html"), url));
        var item = new LlmSearchResults.Item("iPhone 16 Pro 256GB Chinh Hang", url, null);

        var result = service(pages, List.of(web, shopee), new OfferMatcher(0.7, null), item)
                .compare("iphone 16 pro 256");

        assertThat(result.offers()).singleElement().satisfies(priced -> {
            assertThat(priced.offer().source()).isEqualTo("shopee");
            assertThat(priced.offer().sourceType()).isEqualTo(SourceType.MARKETPLACE);
            assertThat(priced.offer().searchUrl()).isEqualTo(searchUrl);
        });
    }

    private PriceCompareService service(Map<String, WebCrawler.Result> pages, List<SearchSource> sources) {
        return service(pages, sources, new OfferMatcher(0.7, null), null);
    }

    private PriceCompareService service(
            Map<String, WebCrawler.Result> pages,
            List<SearchSource> sources,
            OfferMatcher matcher,
            LlmSearchResults.Item onlyChoice) {
        var defaultResults = new LlmSearchResults(List.of(
                new LlmSearchResults.Item("iPhone 16 Pro 256GB Chinh Hang VN/A", PRODUCT_URL, null),
                new LlmSearchResults.Item(
                        "iPhone 16 Pro 512GB Chinh Hang VN/A", "https://tiki.vn/iphone-16-pro-512gb-p2.html", null)));
        return service(
                pages,
                sources,
                matcher,
                new LlmQuery("Apple", "iPhone 16 Pro", "256GB", List.of(), List.of()),
                user -> onlyChoice != null ? new LlmSearchResults(List.of(onlyChoice)) : defaultResults,
                null);
    }

    private PriceCompareService service(
            Map<String, WebCrawler.Result> pages,
            List<SearchSource> sources,
            OfferMatcher matcher,
            LlmQuery llmQuery,
            Function<String, LlmSearchResults> searchAnswer,
            LlmOfferData offerData) {
        var crawler = new WebCrawlService() {
            @Override
            public WebCrawler.Result crawl(WebCrawler.Request request) {
                var page = pages.get(request.url());
                return page != null
                        ? page
                        : new WebCrawler.Result.Failure(request.url(), new IllegalStateException("blocked"));
            }

            @Override
            public List<WebCrawler.Result> crawlAll(List<? extends WebCrawler.Request> requests) {
                var out = new ArrayList<WebCrawler.Result>();
                requests.forEach(r -> out.add(crawl(r)));
                return out;
            }

            @Override
            public void close() {}
        };
        var llm = mock(LlmClient.class);
        when(llm.entity(anyString(), anyString(), eq(LlmQuery.class))).thenReturn(llmQuery);
        when(llm.entity(anyString(), anyString(), eq(LlmSearchResults.class))).thenAnswer(invocation -> {
            var answer = searchAnswer.apply(invocation.getArgument(1));
            return answer != null ? answer : new LlmSearchResults(List.of());
        });
        when(llm.entity(anyString(), anyString(), eq(LlmOfferData.class)))
                .thenReturn(offerData != null ? offerData : new LlmOfferData(null, null, null, null, List.of()));
        var clock = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);
        var voucher = new Promotion(
                "card", null, Scope.PAYMENT, DiscountType.FIXED, new BigDecimal("100000"), null, null, null);
        return new PriceCompareService(
                crawler,
                new LlmQueryNormalizer(llm),
                new SearchResultExtractor(llm),
                new OfferExtractor(llm, clock),
                matcher,
                new PriceCalculator(List.of(voucher)),
                sources,
                3,
                clock);
    }

    private static WebCrawler.Result success(String url, String html, String base) {
        return new WebCrawler.Result.Success(url, "title", PageContentUtils.build(html, base));
    }
}
