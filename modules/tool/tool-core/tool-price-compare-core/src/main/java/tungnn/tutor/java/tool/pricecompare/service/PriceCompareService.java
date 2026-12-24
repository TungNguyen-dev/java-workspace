package tungnn.tutor.java.tool.pricecompare.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;
import tungnn.tutor.java.tool.crawler.service.WebCrawlService;
import tungnn.tutor.java.tool.pricecompare.core.extract.LlmQueryNormalizer;
import tungnn.tutor.java.tool.pricecompare.core.extract.OfferExtractor;
import tungnn.tutor.java.tool.pricecompare.core.extract.SearchResultExtractor;
import tungnn.tutor.java.tool.pricecompare.core.match.OfferMatcher;
import tungnn.tutor.java.tool.pricecompare.core.model.Candidate;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.core.model.RejectedCandidate;
import tungnn.tutor.java.tool.pricecompare.core.model.SourceType;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;
import tungnn.tutor.java.tool.pricecompare.core.pricing.PriceCalculator;
import tungnn.tutor.java.tool.pricecompare.core.search.SearchSource;
import tungnn.tutor.java.tool.pricecompare.utils.UrlUtils;

public final class PriceCompareService {

    private static final System.Logger LOGGER = System.getLogger(PriceCompareService.class.getName());

    private record Pending(Candidate candidate, double score, String reason, String alias) {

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
        var otherVariants = new ArrayList<Candidate>();
        var unpriced = new ArrayList<UnpricedLink>();

        var pending = collectCandidates(query, failures, rejected, otherVariants);
        var offers = crawlOffers(query, pending, failures, rejected, otherVariants, unpriced);
        offers.sort(Comparator.comparing(PricedOffer::finalPrice));
        return new PriceCompareResult(query, offers, rejected, failures, unpriced, otherVariants);
    }

    private List<Pending> collectCandidates(
            ProductQuery query,
            List<String> failures,
            List<RejectedCandidate> rejected,
            List<Candidate> otherVariants) {
        var unique = new LinkedHashMap<String, Pending>();
        var judged = new HashSet<String>();
        List<SearchSource> remaining = new ArrayList<>(sources);
        var rounds = 1 + query.aliases().size();
        for (var round = 0; round < rounds && !remaining.isEmpty(); round++) {
            var alias = round == 0 ? null : query.aliases().get(round - 1);
            var searchText = alias == null ? query.searchText() : alias;
            var requests = new ArrayList<WebCrawler.Request>();
            for (var source : remaining) {
                requests.add(new WebCrawler.Request.PageUrl(source.searchUrl(searchText)));
            }
            var results = crawler.crawlAll(requests);

            var retry = new ArrayList<SearchSource>();
            for (var i = 0; i < remaining.size(); i++) {
                var source = remaining.get(i);
                switch (results.get(i)) {
                    case WebCrawler.Result.Failure failure ->
                        failures.add(source.name() + ": search failed ("
                                + failure.exception().getMessage() + ")");
                    case WebCrawler.Result.Success success -> {
                        var settled = collectFrom(
                                source,
                                query,
                                alias,
                                searchText,
                                requests.get(i).url(),
                                success.content(),
                                unique,
                                judged,
                                failures,
                                rejected,
                                otherVariants);
                        if (!settled) {
                            retry.add(source);
                        }
                    }
                }
            }
            remaining = retry;
        }
        remaining.forEach(source -> failures.add(source.name() + ": no matching product found"));
        return new ArrayList<>(unique.values());
    }

    // Returns false when the page gave no matching product, so the caller may retry with another name.
    private boolean collectFrom(
            SearchSource source,
            ProductQuery query,
            String alias,
            String searchText,
            String searchUrl,
            String content,
            Map<String, Pending> unique,
            Set<String> judged,
            List<String> failures,
            List<RejectedCandidate> rejected,
            List<Candidate> otherVariants) {
        List<Candidate> found;
        try {
            found = searchExtractor.extract(source.name(), searchText, searchUrl, content);
        } catch (RuntimeException e) {
            failures.add(source.name() + ": result extraction failed (" + e.getMessage() + ")");
            return true;
        }
        var accepted = new ArrayList<Pending>();
        LOGGER.log(
                System.Logger.Level.INFO,
                source.name() + ": " + found.size() + " candidate(s) from the search page for '" + searchText + "'");
        for (var candidate : found) {
            var named = candidate;
            if (source.isGeneric()) {
                named = new Candidate(
                        sourceNameOf(candidate.url()),
                        candidate.title(),
                        candidate.url(),
                        candidate.price(),
                        candidate.searchUrl());
            }
            var match = matcher.evaluate(query, named.title(), alias);
            LOGGER.log(
                    System.Logger.Level.INFO,
                    "  " + (match.accepted() ? "accept" : "reject") + " '" + named.title() + "': " + match.reason());
            if (match.accepted()) {
                accepted.add(new Pending(named, match.score(), match.reason(), alias));
            } else if (judged.add(UrlUtils.canonical(named.url()))) {
                if (match.otherVariant()) {
                    otherVariants.add(named);
                } else {
                    rejected.add(new RejectedCandidate(named.source(), named.title(), named.url(), match.reason()));
                }
            }
        }
        accepted.stream()
                .sorted(Comparator.comparingDouble(Pending::score).reversed())
                .limit(top)
                .forEach(
                        p -> unique.putIfAbsent(UrlUtils.canonical(p.candidate().url()), p));
        return !accepted.isEmpty();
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
            ProductQuery query,
            List<Pending> pending,
            List<String> failures,
            List<RejectedCandidate> rejected,
            List<Candidate> otherVariants,
            List<UnpricedLink> unpriced) {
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
                    unpriced.add(new UnpricedLink(
                            candidate.source(),
                            candidate.title(),
                            candidate.url(),
                            "crawl failed (" + failure.exception().getMessage() + ")",
                            candidate.searchUrl()));
                case WebCrawler.Result.Success success -> {
                    var offer = offerExtractor.extract(
                            candidate.source(),
                            candidate.url(),
                            candidate.title(),
                            success.content(),
                            candidate.price());
                    if (offer.isEmpty()) {
                        unpriced.add(new UnpricedLink(
                                candidate.source(),
                                candidate.title(),
                                candidate.url(),
                                "no price found on the page",
                                candidate.searchUrl()));
                        continue;
                    }
                    var recheck = matcher.evaluateRules(query, offer.get().title(), item.alias());
                    // A candidate the model confirmed scores below the threshold by design; only hard rejects count
                    // again.
                    var stillOk = recheck.accepted() || (item.confirmedByModel() && !recheck.hard());
                    if (!stillOk) {
                        if (recheck.otherVariant()) {
                            otherVariants.add(new Candidate(
                                    candidate.source(),
                                    offer.get().title(),
                                    candidate.url(),
                                    offer.get().basePrice(),
                                    candidate.searchUrl()));
                        } else {
                            rejected.add(new RejectedCandidate(
                                    candidate.source(), offer.get().title(), candidate.url(), recheck.reason()));
                        }
                        continue;
                    }
                    var matched = offer.get()
                            .withMatch(item.score(), item.reason())
                            .withOrigin(sourceTypeOf(candidate.source()), candidate.searchUrl());
                    offers.add(calculator.price(matched, today));
                }
            }
        }
        return offers;
    }

    private SourceType sourceTypeOf(String sourceName) {
        return sources.stream()
                .filter(source -> !source.isGeneric() && source.matches(sourceName))
                .findFirst()
                .map(source -> source.marketplace() ? SourceType.MARKETPLACE : SourceType.SHOP)
                .orElse(SourceType.WEB);
    }
}
