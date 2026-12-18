package tungnn.tutor.java.tool.pricecompare.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmQueryNormalizer;
import tungnn.tutor.java.tool.pricecompare.core.extract.OfferExtractor;
import tungnn.tutor.java.tool.pricecompare.core.extract.SearchResultExtractor;
import tungnn.tutor.java.tool.pricecompare.core.match.OfferMatcher;
import tungnn.tutor.java.tool.pricecompare.core.model.Candidate;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.RejectedCandidate;
import tungnn.tutor.java.tool.pricecompare.core.pricing.PriceCalculator;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;
import tungnn.tutor.java.tool.pricecompare.utils.UrlUtils;

public final class PriceCompareService {

    private static final System.Logger LOGGER = System.getLogger(PriceCompareService.class.getName());

    private record Pending(Candidate candidate, double score, String reason) {

        boolean confirmedByModel() {
            return reason != null && reason.startsWith(OfferMatcher.CONFIRMED_REASON);
        }
    }

    private final WebCrawlService crawler;
    private final LlmQueryNormalizer normalizer;
    private final SearchResultExtractor searchExtractor;
    private final OfferExtractor offerExtractor;
    private final OfferMatcher matcher;
    private final PriceCalculator calculator;
    private final List<SearchSource> sources;
    private final int top;
    private final Clock clock;

    public PriceCompareService(
            WebCrawlService crawler,
            LlmQueryNormalizer normalizer,
            SearchResultExtractor searchExtractor,
            OfferExtractor offerExtractor,
            OfferMatcher matcher,
            PriceCalculator calculator,
            List<SearchSource> sources,
            int top,
            Clock clock) {
        this.crawler = Objects.requireNonNull(crawler, "crawler must not be null");
        this.normalizer = Objects.requireNonNull(normalizer, "normalizer must not be null");
        this.searchExtractor = Objects.requireNonNull(searchExtractor, "searchExtractor must not be null");
        this.offerExtractor = Objects.requireNonNull(offerExtractor, "offerExtractor must not be null");
        this.matcher = Objects.requireNonNull(matcher, "matcher must not be null");
        this.calculator = Objects.requireNonNull(calculator, "calculator must not be null");
        this.sources = List.copyOf(sources);
        this.top = top;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public PriceCompareResult compare(String productName) {
        var query = normalizer.normalize(productName);
        LOGGER.log(
                System.Logger.Level.INFO, "Searching '" + query.searchText() + "' on " + sources.size() + " source(s)");
        var failures = new ArrayList<String>();
        var rejected = new ArrayList<RejectedCandidate>();

        var pending = collectCandidates(query, failures, rejected);
        var offers = crawlOffers(query, pending, failures, rejected);
        offers.sort(Comparator.comparing(PricedOffer::finalPrice));
        return new PriceCompareResult(query, offers, rejected, failures);
    }

    private List<Pending> collectCandidates(
            tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery query,
            List<String> failures,
            List<RejectedCandidate> rejected) {
        var requests = new ArrayList<WebCrawler.Request>();
        for (var source : sources) {
            requests.add(new WebCrawler.Request.PageUrl(source.searchUrl(query.searchText())));
        }
        var results = crawler.crawlAll(requests);

        var unique = new LinkedHashMap<String, Pending>();
        for (var i = 0; i < sources.size(); i++) {
            var source = sources.get(i);
            switch (results.get(i)) {
                case WebCrawler.Result.Failure failure ->
                    failures.add(source.name() + ": search failed ("
                            + failure.exception().getMessage() + ")");
                case WebCrawler.Result.Success success -> {
                    List<Candidate> found;
                    try {
                        found = searchExtractor.extract(source.name(), query, success.content());
                    } catch (RuntimeException e) {
                        failures.add(source.name() + ": result extraction failed (" + e.getMessage() + ")");
                        continue;
                    }
                    var accepted = new ArrayList<Pending>();
                    LOGGER.log(
                            System.Logger.Level.INFO,
                            source.name() + ": " + found.size() + " candidate(s) from the search page");
                    for (var candidate : found) {
                        var named = candidate;
                        if (source.isGeneric()) {
                            named = new Candidate(
                                    sourceNameOf(candidate.url()),
                                    candidate.title(),
                                    candidate.url(),
                                    candidate.price());
                        }
                        var match = matcher.evaluate(query, named.title());
                        LOGGER.log(
                                System.Logger.Level.INFO,
                                "  " + (match.accepted() ? "accept" : "reject") + " '" + named.title() + "': "
                                        + match.reason());
                        if (match.accepted()) {
                            accepted.add(new Pending(named, match.score(), match.reason()));
                        } else {
                            rejected.add(
                                    new RejectedCandidate(named.source(), named.title(), named.url(), match.reason()));
                        }
                    }
                    accepted.stream()
                            .sorted(Comparator.comparingDouble(Pending::score).reversed())
                            .limit(top)
                            .forEach(p -> unique.putIfAbsent(
                                    UrlUtils.canonical(p.candidate().url()), p));
                    if (accepted.isEmpty()) {
                        failures.add(source.name() + ": no matching product found");
                    }
                }
            }
        }
        return new ArrayList<>(unique.values());
    }

    private String sourceNameOf(String url) {
        var host = UrlUtils.hostName(url);
        return sources.stream()
                .filter(source -> !source.isGeneric() && host.contains(source.hostFragment()))
                .map(SearchSource::name)
                .findFirst()
                .orElse(host);
    }

    private List<PricedOffer> crawlOffers(
            tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery query,
            List<Pending> pending,
            List<String> failures,
            List<RejectedCandidate> rejected) {
        var offers = new ArrayList<PricedOffer>();
        if (pending.isEmpty()) {
            return offers;
        }
        var requests = pending.stream()
                .<WebCrawler.Request>map(
                        p -> new WebCrawler.Request.PageUrl(p.candidate().url()))
                .toList();
        var results = crawler.crawlAll(requests);
        var today = LocalDate.now(clock);
        for (var i = 0; i < pending.size(); i++) {
            var item = pending.get(i);
            var candidate = item.candidate();
            switch (results.get(i)) {
                case WebCrawler.Result.Failure failure ->
                    failures.add(candidate.url() + ": crawl failed ("
                            + failure.exception().getMessage() + ")");
                case WebCrawler.Result.Success success -> {
                    var offer = offerExtractor.extract(
                            candidate.source(),
                            candidate.url(),
                            candidate.title(),
                            success.content(),
                            candidate.price());
                    if (offer.isEmpty()) {
                        failures.add(candidate.url() + ": no price found on the page");
                        continue;
                    }
                    var recheck = matcher.evaluateRules(query, offer.get().title());
                    // A candidate the model confirmed scores below the threshold by design; only hard rejects count
                    // again.
                    var stillOk = recheck.accepted() || (item.confirmedByModel() && !recheck.hard());
                    if (!stillOk) {
                        rejected.add(new RejectedCandidate(
                                candidate.source(), offer.get().title(), candidate.url(), recheck.reason()));
                        continue;
                    }
                    offers.add(calculator.price(offer.get().withMatch(item.score(), item.reason()), today));
                }
            }
        }
        return offers;
    }
}
