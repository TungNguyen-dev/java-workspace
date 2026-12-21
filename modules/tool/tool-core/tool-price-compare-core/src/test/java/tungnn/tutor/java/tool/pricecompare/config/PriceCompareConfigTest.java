package tungnn.tutor.java.tool.pricecompare.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;

class PriceCompareConfigTest {

    @Test
    void shouldStillReadAConfigWrittenBeforeTheNewFieldsExisted() {
        var config = PriceCompareConfig.parse("""
            {"top": 2,
             "vouchers": [{"label": "Card", "source": "tiki", "scope": "PAYMENT", "type": "PERCENT",
                           "value": 5, "cap": 500000, "minOrder": 10000000, "expires": "2027-03-31"}],
             "sources": [{"name": "tiki", "searchUrlTemplate": "https://tiki.vn/search?q={q}",
                          "hostFragment": "tiki.vn", "antiBot": false}]}
            """);

        assertThat(config.top()).isEqualTo(2);
        assertThat(config.vouchers()).singleElement().satisfies(voucher -> {
            assertThat(voucher.scope()).isEqualTo(Scope.PAYMENT);
            assertThat(voucher.code()).isNull();
            assertThat(voucher.stackable()).isNull();
        });
        assertThat(config.sources())
                .singleElement()
                .satisfies(source -> assertThat(source.marketplace()).isFalse());
    }

    @Test
    void shouldReadTheNewVoucherAndSourceFields() {
        var config = PriceCompareConfig.parse("""
            {"vouchers": [{"label": "Shop", "scope": "SHOP", "type": "FIXED", "value": 100000,
                           "code": "SALE100", "conditions": "members only", "stackable": true}],
             "sources": [{"name": "phongvu", "searchUrlTemplate": "https://phongvu.vn/search?q={q}",
                          "hostFragment": "phongvu.vn", "antiBot": false, "marketplace": true}]}
            """);

        assertThat(config.vouchers()).singleElement().satisfies(voucher -> {
            assertThat(voucher.code()).isEqualTo("SALE100");
            assertThat(voucher.conditions()).isEqualTo("members only");
            assertThat(voucher.isStackable()).isTrue();
        });
        assertThat(config.sources())
                .singleElement()
                .satisfies(source -> assertThat(source.marketplace()).isTrue());
    }
}
