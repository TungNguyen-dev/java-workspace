package tungnn.tutor.java.tool.pricecompare.core.crawl;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class PriceWebCrawlerTest {

    private static final Pattern PRICE = Pattern.compile(PriceWebCrawler.PRICE_PATTERN, Pattern.CASE_INSENSITIVE);

    @Test
    void shouldRecognizeVietnameseDongPrices() {
        assertThat(PRICE.matcher("iPhone 17 256GB 28.990.000đ").find()).isTrue();
        assertThat(PRICE.matcher("Giá 11.165.000 ₫").find()).isTrue();
        assertThat(PRICE.matcher("990.000 VND").find()).isTrue();
        assertThat(PRICE.matcher("5.000.000 vnd").find()).isTrue();
    }

    @Test
    void shouldIgnoreMenuAndFooterTextWithoutAPrice() {
        assertThat(PRICE.matcher("Sạc dự phòng Ốp lưng Chính sách bảo hành 1800.1060")
                        .find())
                .isFalse();
        assertThat(PRICE.matcher("Đã bán 70,5k 4.9").find()).isFalse();
    }
}
