package tungnn.tutor.java.tool.pricecompare.core.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.pricecompare.core.model.DiscountType;
import tungnn.tutor.java.tool.pricecompare.core.model.Offer;
import tungnn.tutor.java.tool.pricecompare.core.model.Promotion;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;

class PriceCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    void shouldCapPercentDiscount() {
        var voucher = promo("10% max 50k", Scope.SHOP, DiscountType.PERCENT, "10", "50000", null);

        var priced = new PriceCalculator(List.of(voucher)).price(offer("1000000", null), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("950000");
        assertThat(priced.applied()).hasSize(1);
    }

    @Test
    void shouldSkipVoucherBelowMinOrder() {
        var voucher = promo("100k off 1.5m", Scope.PLATFORM, DiscountType.FIXED, "100000", null, "1500000");

        var priced = new PriceCalculator(List.of(voucher)).price(offer("1000000", null), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("1000000");
        assertThat(priced.applied()).isEmpty();
    }

    @Test
    void shouldApplyScopesInFixedOrder() {
        var shop = promo("shop 5%", Scope.SHOP, DiscountType.PERCENT, "5", null, null);
        var payment = promo("card 200k", Scope.PAYMENT, DiscountType.FIXED, "200000", null, "900000");

        var priced = new PriceCalculator(List.of(payment, shop)).price(offer("1000000", null), TODAY);

        // 1,000,000 - 5% = 950,000; the card needs 900,000 and still qualifies; 950,000 - 200,000 = 750,000
        assertThat(priced.finalPrice()).isEqualByComparingTo("750000");
        assertThat(priced.applied()).extracting(a -> a.scope()).containsExactly(Scope.SHOP, Scope.PAYMENT);
    }

    @Test
    void shouldUseOnlyTheBestVoucherPerScope() {
        var small = promo("small", Scope.SHOP, DiscountType.FIXED, "30000", null, null);
        var big = promo("big", Scope.SHOP, DiscountType.FIXED, "80000", null, null);

        var priced = new PriceCalculator(List.of(small, big)).price(offer("1000000", null), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("920000");
        assertThat(priced.applied()).hasSize(1);
    }

    @Test
    void shouldNotGoBelowZero() {
        var voucher = promo("huge", Scope.SHOP, DiscountType.FIXED, "5000000", null, null);

        var priced = new PriceCalculator(List.of(voucher)).price(offer("1000000", null), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("0");
    }

    @Test
    void shouldRoundHalfUpToWholeDong() {
        var voucher = promo("3.3%", Scope.SHOP, DiscountType.PERCENT, "3.3", null, null);

        var priced = new PriceCalculator(List.of(voucher)).price(offer("10001", null), TODAY);

        // 10,001 * 3.3% = 330.033 -> 330
        assertThat(priced.finalPrice()).isEqualByComparingTo("9671");
    }

    @Test
    void shouldAddShippingBeforePaymentDiscount() {
        var payment = promo("card 10%", Scope.PAYMENT, DiscountType.PERCENT, "10", null, null);

        var priced = new PriceCalculator(List.of(payment)).price(offer("1000000", "50000"), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("945000");
    }

    @Test
    void shouldIgnoreExpiredAndOtherSourceVouchers() {
        var expired = new Promotion(
                "old", null, Scope.SHOP, DiscountType.FIXED, new BigDecimal("50000"), null, null, TODAY.minusDays(1));
        var otherShop = new Promotion(
                "shopee only", "shopee", Scope.PLATFORM, DiscountType.FIXED, new BigDecimal("50000"), null, null, null);

        var priced = new PriceCalculator(List.of(expired, otherShop)).price(offer("1000000", null), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("1000000");
    }

    @Test
    void shouldCombinePagePromotionsWithUserVouchers() {
        var pagePromo = promo("page", Scope.SHOP, DiscountType.FIXED, "100000", null, null);
        var platform = promo("platform", Scope.PLATFORM, DiscountType.FIXED, "20000", null, null);
        var offer = new Offer(
                "tgdd",
                "https://x/p",
                "t",
                null,
                new BigDecimal("1000000"),
                List.of(pagePromo),
                null,
                Instant.EPOCH,
                1,
                "");

        var priced = new PriceCalculator(List.of(platform)).price(offer, TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("880000");
    }

    @Test
    void shouldCountOnlyTheLargerPagePromotionWhenStackingIsUnclear() {
        var shop = pagePromo("shop 100k", Scope.SHOP, "100000", null);
        var platform = pagePromo("platform 150k", Scope.PLATFORM, "150000", null);

        var priced = new PriceCalculator(List.of()).price(offerWith(shop, platform), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("850000");
        assertThat(priced.applied())
                .singleElement()
                .satisfies(d -> assertThat(d.label()).isEqualTo("platform 150k"));
        assertThat(priced.notes()).containsExactly("Not counted: shop 100k (stacking is unclear)");
    }

    @Test
    void shouldStackPagePromotionsTheModelSaidCanStack() {
        var shop = pagePromo("shop 100k", Scope.SHOP, "100000", true);
        var platform = pagePromo("platform 150k", Scope.PLATFORM, "150000", true);

        var priced = new PriceCalculator(List.of()).price(offerWith(shop, platform), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("750000");
        assertThat(priced.notes()).isEmpty();
    }

    @Test
    void shouldReportThePriceWithoutAnUnverifiedUserVoucher() {
        var voucher = promo("mine", Scope.PLATFORM, DiscountType.FIXED, "50000", null, null);

        var priced = new PriceCalculator(List.of(voucher)).price(offer("1000000", null), TODAY);

        assertThat(priced.finalPrice()).isEqualByComparingTo("950000");
        assertThat(priced.usesUnverifiedVoucher()).isTrue();
        assertThat(priced.priceWithoutUserVoucher()).isEqualByComparingTo("1000000");
        assertThat(priced.applied())
                .singleElement()
                .satisfies(d -> assertThat(d.userVoucher()).isTrue());
    }

    @Test
    void shouldNotFlagAVoucherThatWasNotApplied() {
        var voucher = promo("mine", Scope.PLATFORM, DiscountType.FIXED, "50000", null, "5000000");

        var priced = new PriceCalculator(List.of(voucher)).price(offer("1000000", null), TODAY);

        assertThat(priced.usesUnverifiedVoucher()).isFalse();
    }

    private static Promotion pagePromo(String label, Scope scope, String value, Boolean stackable) {
        return new Promotion(
                label,
                null,
                scope,
                DiscountType.FIXED,
                new BigDecimal(value),
                null,
                null,
                null,
                "CODE",
                null,
                stackable);
    }

    private static Offer offerWith(Promotion... promotions) {
        return new Offer(
                "tiki",
                "https://tiki.vn/p",
                "item",
                null,
                new BigDecimal("1000000"),
                List.of(promotions),
                null,
                Instant.EPOCH,
                1,
                "");
    }

    private static Promotion promo(
            String label, Scope scope, DiscountType type, String value, String cap, String minOrder) {
        return new Promotion(
                label,
                null,
                scope,
                type,
                new BigDecimal(value),
                cap == null ? null : new BigDecimal(cap),
                minOrder == null ? null : new BigDecimal(minOrder),
                null);
    }

    private static Offer offer(String sale, String shipping) {
        return new Offer(
                "tiki",
                "https://tiki.vn/p",
                "item",
                null,
                new BigDecimal(sale),
                List.of(),
                shipping == null ? null : new BigDecimal(shipping),
                Instant.EPOCH,
                1,
                "");
    }
}
