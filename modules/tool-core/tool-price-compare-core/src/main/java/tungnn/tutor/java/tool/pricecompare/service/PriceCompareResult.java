package tungnn.tutor.java.tool.pricecompare.service;

import java.util.List;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;
import tungnn.tutor.java.tool.pricecompare.core.model.RejectedCandidate;

public record PriceCompareResult(
        ProductQuery query, List<PricedOffer> offers, List<RejectedCandidate> rejected, List<String> failures) {

    public PriceCompareResult {
        offers = List.copyOf(offers);
        rejected = List.copyOf(rejected);
        failures = List.copyOf(failures);
    }
}
