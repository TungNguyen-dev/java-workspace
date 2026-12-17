package tungnn.tutor.java.tool.pricecompare.core.match;

import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;

public interface MatchConfirmer {

    boolean confirm(ProductQuery query, String title);
}
