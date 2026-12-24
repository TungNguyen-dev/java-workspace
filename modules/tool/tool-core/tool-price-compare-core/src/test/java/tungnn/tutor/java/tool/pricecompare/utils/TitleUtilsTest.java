package tungnn.tutor.java.tool.pricecompare.utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TitleUtilsTest {

    @Test
    void shouldCutTheCardTextAtTheFirstPrice() {
        var raw =
                "Camera hành động DJI Action 6 Standard 11.165.000đ Smember giảm đến 112.000đ Trả góp 0% PMH 559,000 ₫"
                        + " PHỤ KIỆN CHÍNH HÃNG - GIÁ TỐT";

        assertThat(TitleUtils.productName(raw)).isEqualTo("Camera hành động DJI Action 6 Standard");
    }

    @Test
    void shouldDropALeadingPriceAndTheTrailingStockLabels() {
        var raw =
                "AD 10.990.000₫ DJI Camera hành động DJI Osmo Action 4 - Hàng chính hãng Đã bán 1 2 Phân loại Giao thứ"
                        + " 7, 19/12";

        assertThat(TitleUtils.productName(raw)).isEqualTo("DJI Camera hành động DJI Osmo Action 4 - Hàng chính hãng");
    }

    @Test
    void shouldKeepTheUsedMarkerThatPrecedesTheStockLabel() {
        var raw = "Camera DJI Action 6 Standard (Hàng Chính Hãng) - Cũ Hết hàng 8.000.000đ 11.165.000đ";

        assertThat(TitleUtils.productName(raw)).isEqualTo("Camera DJI Action 6 Standard (Hàng Chính Hãng) - Cũ");
    }

    @Test
    void shouldReturnAPlainTitleUnchangedAndHandleNull() {
        assertThat(TitleUtils.productName("iPhone 16 Pro 256GB")).isEqualTo("iPhone 16 Pro 256GB");
        assertThat(TitleUtils.productName(null)).isEmpty();
    }
}
