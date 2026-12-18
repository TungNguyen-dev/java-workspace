package tungnn.tutor.java.tool.pricecompare.core.match;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;

class OfferMatcherTest {

    private final ProductQuery query =
            new ProductQuery("iPhone 16 Pro 256GB", "Apple", "iPhone 16 Pro", "256GB", List.of(), List.of());
    private final OfferMatcher matcher = new OfferMatcher(0.7, null);

    @Test
    void shouldAcceptTheSameProductAndVariant() {
        assertThat(matcher.evaluate(query, "Điện thoại Apple iPhone 16 Pro 256GB Chính hãng VN/A")
                        .accepted())
                .isTrue();
    }

    @Test
    void shouldRejectAnotherStorageVariant() {
        var match = matcher.evaluate(query, "iPhone 16 Pro 512GB Chính hãng");

        assertThat(match.accepted()).isFalse();
        assertThat(match.reason()).contains("variant");
    }

    @Test
    void shouldRejectUsedAndAccessoryListings() {
        assertThat(matcher.evaluate(query, "iPhone 16 Pro 256GB cũ like new").accepted())
                .isFalse();
        assertThat(matcher.evaluate(query, "Ốp lưng iPhone 16 Pro 256GB").accepted())
                .isFalse();
    }

    @Test
    void shouldRejectADifferentModel() {
        assertThat(matcher.evaluate(query, "iPhone 15 Plus 256GB").accepted()).isFalse();
    }

    @Test
    void shouldHonourQueryExcludeKeywords() {
        var withExclude = new ProductQuery("x", null, "Sony WH-1000XM5", null, List.of(), List.of("tặng kèm"));

        assertThat(matcher.evaluate(withExclude, "Sony WH-1000XM5 tặng kèm túi").accepted())
                .isFalse();
    }

    @Test
    void shouldAskTheConfirmerOnlyForAmbiguousScores() {
        var asked = new java.util.ArrayList<String>();
        var confirming = new OfferMatcher(0.7, (q, title) -> {
            asked.add(title);
            return true;
        });

        var ambiguous = confirming.evaluate(query, "iPhone 16 Pro Titan");
        var clear = confirming.evaluate(query, "Tai nghe Sony");

        assertThat(ambiguous.accepted()).isTrue();
        assertThat(clear.accepted()).isFalse();
        assertThat(asked).containsExactly("iPhone 16 Pro Titan");
    }

    @Test
    void shouldTreatSpacedAndJoinedStorageAsTheSameToken() {
        var spaced = new ProductQuery("iPhone 16 Pro 256 GB", null, "iPhone 16 Pro", "256 GB", List.of(), List.of());

        assertThat(matcher.evaluate(spaced, "iPhone 16 Pro 256GB Chính hãng").accepted())
                .isTrue();
    }

    @Test
    void shouldTreatAShortGAsGigabytesForCommonStorageSizes() {
        assertThat(matcher.evaluate(query, "iPhone 16 Pro 256G Chính hãng").accepted())
                .isTrue();
    }

    @Test
    void shouldNotTreatANetwork5GAsStorage() {
        assertThat(matcher.evaluate(query, "iPhone 16 Pro 5G 256GB Chính hãng").accepted())
                .isTrue();
    }

    @Test
    void shouldNeverConfirmAHardReject() {
        var confirming = new OfferMatcher(0.7, (q, title) -> true);

        assertThat(confirming.evaluate(query, "iPhone 16 Pro 512GB").accepted()).isFalse();
    }
}
