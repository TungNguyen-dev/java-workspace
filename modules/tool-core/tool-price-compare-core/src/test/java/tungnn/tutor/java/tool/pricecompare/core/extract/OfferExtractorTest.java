package tungnn.tutor.java.tool.pricecompare.core.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;
import tungnn.tutor.java.tool.pricecompare.core.model.DiscountType;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;

class OfferExtractorTest {

    private static final String URL = "https://tiki.vn/p1";

    @Test
    void shouldPreferStructuredPriceOverTheModel() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), URL);
        var llm = new LlmOfferData("t", null, new BigDecimal("29990000"), null, List.of());

        var offer = extractorReturning(llm)
                .extract("tiki", URL, "fallback", content)
                .orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("26990000");
    }

    @Test
    void shouldRejectPricesAndPromotionNumbersMissingFromThePage() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), URL);
        var llm = new LlmOfferData(
                "iPhone 16 Pro 256GB",
                new BigDecimal("99999999"),
                new BigDecimal("27490000"),
                new BigDecimal("777"),
                List.of(new LlmOfferData.Promotion("made up", "SHOP", "FIXED", new BigDecimal("123456"), null, null)));

        var offer = extractorReturning(llm)
                .extract("tgdd", URL, "fallback", content)
                .orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("27490000");
        assertThat(offer.listPrice()).isNull();
        assertThat(offer.shippingFee()).isNull();
        assertThat(offer.pagePromotions()).isEmpty();
    }

    @Test
    void shouldKeepPromotionsWhoseNumbersAppearOnThePage() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), URL);
        var llm = new LlmOfferData(
                null,
                new BigDecimal("29990000"),
                null,
                new BigDecimal("30000"),
                List.of(new LlmOfferData.Promotion(
                        "VPBank 5%",
                        "shop", "percent", new BigDecimal("5"), new BigDecimal("500000"), new BigDecimal("10000000"))));

        var offer = extractorReturning(llm)
                .extract("tiki", URL, "fallback", content)
                .orElseThrow();

        assertThat(offer.listPrice()).isEqualByComparingTo("29990000");
        assertThat(offer.shippingFee()).isEqualByComparingTo("30000");
        assertThat(offer.pagePromotions()).singleElement().satisfies(promotion -> {
            assertThat(promotion.scope()).isEqualTo(Scope.SHOP);
            assertThat(promotion.type()).isEqualTo(DiscountType.PERCENT);
        });
    }

    @Test
    void shouldTurnPaymentPromotionsIntoNotesInsteadOfDiscounts() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), URL);
        var llm = new LlmOfferData(
                null,
                null,
                null,
                null,
                List.of(new LlmOfferData.Promotion(
                        "VPBank 5%",
                        "payment",
                        "percent",
                        new BigDecimal("5"),
                        new BigDecimal("500000"),
                        new BigDecimal("10000000"))),
                List.of("Free charger"),
                null,
                null);

        var offer = extractorReturning(llm)
                .extract("tiki", URL, "fallback", content)
                .orElseThrow();

        assertThat(offer.pagePromotions()).isEmpty();
        assertThat(offer.notes()).contains("Payment offer not counted: VPBank 5%", "Free charger");
    }

    @Test
    void shouldKeepTheCodeOnlyWhenItAppearsOnThePageAndParseTheExpiry() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), URL);
        var llm = new LlmOfferData(
                null,
                null,
                null,
                null,
                List.of(
                        new LlmOfferData.Promotion(
                                "Real",
                                "shop",
                                "percent",
                                new BigDecimal("5"),
                                new BigDecimal("500000"),
                                new BigDecimal("10000000"),
                                "NOT-ON-THE-PAGE",
                                "members only",
                                "2027-03-31",
                                true),
                        new LlmOfferData.Promotion(
                                "Bad date",
                                "platform",
                                "percent",
                                new BigDecimal("5"),
                                null,
                                null,
                                null,
                                null,
                                "next week",
                                null)),
                null,
                null,
                null);

        var offer = extractorReturning(llm)
                .extract("tiki", URL, "fallback", content)
                .orElseThrow();

        assertThat(offer.pagePromotions()).hasSize(2);
        var real = offer.pagePromotions().get(0);
        assertThat(real.code()).isNull();
        assertThat(real.conditions()).isEqualTo("members only");
        assertThat(real.expires()).hasToString("2027-03-31");
        assertThat(real.isStackable()).isTrue();
        assertThat(offer.pagePromotions().get(1).expires()).isNull();
    }

    @Test
    void shouldUseTheRegularPriceWhenTheSalePriceIsAFlashPrice() {
        var content = PageContentUtils.build(
                "<html><body><p>Flash sale 27.490.000 d, gia thuong 29.990.000 d</p></body></html>", URL);
        var llm = new LlmOfferData(
                "t",
                null,
                new BigDecimal("27490000"),
                null,
                List.of(),
                null,
                new BigDecimal("27490000"),
                new BigDecimal("29990000"));

        var offer =
                extractorReturning(llm).extract("x", URL, "t", content, null).orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("29990000");
        assertThat(offer.notes()).anyMatch(note -> note.contains("Flash price"));
    }

    @Test
    void shouldDropAListPriceThatIsNotAboveTheSalePrice() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), URL);
        var llm = new LlmOfferData("t", new BigDecimal("16"), new BigDecimal("27490000"), null, List.of());

        var offer = extractorReturning(llm).extract("x", URL, "t", content).orElseThrow();

        assertThat(offer.listPrice()).isNull();
    }

    @Test
    void shouldRejectAPercentPromotionWhoseNumberIsNotShownAsAPercent() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), URL);
        // 16 appears on the page (iPhone 16) but never as 16%
        var llm = new LlmOfferData(
                "t",
                null,
                new BigDecimal("27490000"),
                null,
                List.of(new LlmOfferData.Promotion("fake", "PLATFORM", "PERCENT", new BigDecimal("16"), null, null)));

        var offer = extractorReturning(llm).extract("x", URL, "t", content).orElseThrow();

        assertThat(offer.pagePromotions()).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenNoPriceCanBeTrusted() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), URL);
        var llm = new LlmOfferData("t", null, new BigDecimal("5"), null, List.of());

        assertThat(extractorReturning(llm).extract("x", URL, "t", content)).isEmpty();
    }

    @Test
    void shouldStillUseStructuredPriceWhenTheModelFails() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), URL);
        var client = mock(LlmClient.class);
        when(client.entity(anyString(), anyString(), eq(LlmOfferData.class)))
                .thenThrow(new IllegalStateException("down"));

        var offer = new OfferExtractor(client, clock())
                .extract("tiki", URL, "fallback", content)
                .orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("26990000");
        assertThat(offer.pagePromotions()).isEmpty();
    }

    @Test
    void shouldFallBackToTheSearchPriceWhenTheModelPriceIsFarBelowIt() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), URL);
        var llm = new LlmOfferData("t", null, new BigDecimal("27490000"), null, List.of());

        var offer = extractorReturning(llm)
                .extract("x", URL, "t", content, new BigDecimal("90000000"))
                .orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("90000000");
    }

    @Test
    void shouldKeepTheStructuredPriceEvenWhenTheSearchPriceDiffers() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), URL);
        var llm = new LlmOfferData("t", null, null, null, List.of());

        var offer = extractorReturning(llm)
                .extract("tiki", URL, "t", content, new BigDecimal("90000000"))
                .orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("26990000");
    }

    @Test
    void shouldKeepTheModelPriceWhenNoSearchPriceIsKnown() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), URL);
        var llm = new LlmOfferData("t", null, new BigDecimal("27490000"), null, List.of());

        var offer =
                extractorReturning(llm).extract("x", URL, "t", content, null).orElseThrow();

        assertThat(offer.salePrice()).isEqualByComparingTo("27490000");
    }

    private static OfferExtractor extractorReturning(LlmOfferData data) {
        var client = mock(LlmClient.class);
        when(client.entity(anyString(), anyString(), eq(LlmOfferData.class))).thenReturn(data);
        return new OfferExtractor(client, clock());
    }

    private static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);
    }
}
