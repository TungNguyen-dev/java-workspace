package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.math.BigDecimal;
import java.util.List;

public record LlmSearchResults(List<Item> results) {

    public record Item(String title, String url, BigDecimal price) {}
}
