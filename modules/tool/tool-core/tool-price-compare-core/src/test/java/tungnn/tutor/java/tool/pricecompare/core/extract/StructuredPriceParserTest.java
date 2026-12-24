package tungnn.tutor.java.tool.pricecompare.core.extract;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;

class StructuredPriceParserTest {

    @Test
    void shouldReadPriceFromJsonLd() {
        var content = PageContentUtils.build(FixtureUtils.read("product-jsonld.html"), "https://tiki.vn/p1");

        var parsed = StructuredPriceParser.parse(content);

        assertThat(parsed).isPresent();
        assertThat(parsed.get().salePrice()).isEqualByComparingTo("26990000");
        assertThat(parsed.get().title()).contains("iPhone 16 Pro 256GB");
    }

    @Test
    void shouldReadGraphAndOfferArrays() {
        var content = PageContentUtils.STRUCTURED
                + "\nJSONLD: {\"@graph\":[{\"@type\":\"WebSite\"},{\"@type\":[\"Product\"],"
                + "\"name\":\"X\",\"offers\":[{\"price\":\"1.500.000\"}]}]}\n\n" + PageContentUtils.PAGE + "\nbody";

        assertThat(StructuredPriceParser.parse(content).orElseThrow().salePrice())
                .isEqualByComparingTo("1500000");
    }

    @Test
    void shouldReadNumericJsonLdPricesWithoutExponentNotation() {
        var content = PageContentUtils.STRUCTURED
                + "\nJSONLD: {\"@type\":\"Product\",\"name\":\"X\",\"offers\":{\"price\":15990000.0}}\n\n"
                + PageContentUtils.PAGE + "\nbody";

        assertThat(StructuredPriceParser.parse(content).orElseThrow().salePrice())
                .isEqualByComparingTo("15990000");
    }

    @Test
    void shouldFallBackToMetaTags() {
        var content = PageContentUtils.STRUCTURED + "\nMETA product:price:amount=2490000\n\n" + PageContentUtils.PAGE
                + "\nbody";

        assertThat(StructuredPriceParser.parse(content).orElseThrow().salePrice())
                .isEqualByComparingTo("2490000");
    }

    @Test
    void shouldReturnEmptyWithoutStructuredData() {
        var content = PageContentUtils.build(FixtureUtils.read("product-plain.html"), "https://x.vn/p");

        assertThat(StructuredPriceParser.parse(content)).isEmpty();
    }

    @Test
    void shouldIgnoreBrokenJsonLd() {
        var content = PageContentUtils.STRUCTURED + "\nJSONLD: {not json\n\n" + PageContentUtils.PAGE + "\nbody";

        assertThat(StructuredPriceParser.parse(content)).isEmpty();
    }
}
