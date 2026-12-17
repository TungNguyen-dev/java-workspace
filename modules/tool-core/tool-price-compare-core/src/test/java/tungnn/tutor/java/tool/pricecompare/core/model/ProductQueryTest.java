package tungnn.tutor.java.tool.pricecompare.core.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProductQueryTest {

    @Test
    void shouldNotRepeatTheBrandWhenTheModelAlreadyHasIt() {
        var query = new ProductQuery(
                "Dji action 6 Standard Combo", "DJI", "DJI Action 6", "Standard Combo", List.of(), List.of());

        assertThat(query.searchText()).isEqualTo("DJI Action 6 Standard Combo");
    }

    @Test
    void shouldPutTheBrandFirstWhenTheModelLacksIt() {
        var query = new ProductQuery("iphone 16 pro 256", "Apple", "iPhone 16 Pro", "256GB", List.of(), List.of());

        assertThat(query.searchText()).isEqualTo("Apple iPhone 16 Pro 256GB");
    }
}
