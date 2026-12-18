package tungnn.tutor.java.tool.pricecompare.service;

import java.util.List;
import tungnn.tutor.java.tool.pricecompare.core.model.Candidate;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.core.model.RejectedCandidate;
import tungnn.tutor.java.tool.pricecompare.core.model.UnpricedLink;

public record PriceCompareResult(
        ProductQuery query,
        List<PricedOffer> offers,
        List<RejectedCandidate> rejected,
        List<String> failures,
        List<UnpricedLink> unpriced,
        List<Candidate> otherVariants) {

    public PriceCompareResult {
        offers = List.copyOf(offers);
        rejected = List.copyOf(rejected);
        failures = List.copyOf(failures);
        unpriced = unpriced == null ? List.of() : List.copyOf(unpriced);
        otherVariants = otherVariants == null ? List.of() : List.copyOf(otherVariants);
    }

    public PriceCompareResult(
            ProductQuery query, List<PricedOffer> offers, List<RejectedCandidate> rejected, List<String> failures) {
        this(query, offers, rejected, failures, List.of(), List.of());
    }
}
