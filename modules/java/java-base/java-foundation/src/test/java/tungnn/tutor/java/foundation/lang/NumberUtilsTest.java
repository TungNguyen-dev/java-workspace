package tungnn.tutor.java.foundation.lang;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.junit.jupiter.api.Test;

class NumberUtilsTest {

    @Test
    void parsesSafely() {
        assertThat(NumberUtils.toInt(" 42 ", 0)).isEqualTo(42);
        assertThat(NumberUtils.toInt("99999999999", -1)).isEqualTo(-1);
        assertThat(NumberUtils.toLong(null, 7L)).isEqualTo(7L);
        assertThat(NumberUtils.toDouble("1.5", 0)).isEqualTo(1.5);
        assertThat(NumberUtils.parseDouble("abc")).isEmpty();
        assertThat(NumberUtils.isNumeric("-3.2e4")).isTrue();
        assertThat(NumberUtils.isNumeric("NaN")).isFalse();
    }

    @Test
    void roundsClampsAndCompares() {
        assertThat(NumberUtils.round(2.675, 2, RoundingMode.HALF_UP)).isEqualTo(2.68);
        assertThat(NumberUtils.round(new BigDecimal("1.25"), 1, RoundingMode.HALF_EVEN))
                .isEqualByComparingTo("1.2");
        assertThat(NumberUtils.clamp(15L, 0, 10)).isEqualTo(10);
        assertThat(NumberUtils.clamp(-1.5, 0.0, 1.0)).isZero();
        assertThat(NumberUtils.isBetween(5, 5, 6)).isTrue();
    }

    @Test
    void computesPercentage() {
        assertThat(NumberUtils.percentage(BigDecimal.ONE, BigDecimal.valueOf(3), 2))
                .isEqualByComparingTo("33.33");
        assertThatThrownBy(() -> NumberUtils.percentage(BigDecimal.ONE, BigDecimal.ZERO, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
