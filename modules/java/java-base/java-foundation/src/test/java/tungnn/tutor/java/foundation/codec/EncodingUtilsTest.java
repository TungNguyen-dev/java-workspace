package tungnn.tutor.java.foundation.codec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EncodingUtilsTest {

    @Test
    void encodesBase64() {
        assertThat(EncodingUtils.base64Encode("ab")).isEqualTo("YWI=");
        assertThat(EncodingUtils.base64DecodeToString("YWI=")).isEqualTo("ab");
        assertThat(EncodingUtils.base64UrlEncode(new byte[] {(byte) 0xfb, (byte) 0xff}))
                .isEqualTo("-_8");
        assertThat(EncodingUtils.base64UrlDecode("-_8")).containsExactly(0xfb, 0xff);
        assertThat(EncodingUtils.base64UrlDecodeToString(EncodingUtils.base64UrlEncode("Huế")))
                .isEqualTo("Huế");
    }

    @Test
    void encodesHexAndUrl() {
        assertThat(EncodingUtils.hexEncode(new byte[] {0, 15, (byte) 255})).isEqualTo("000fff");
        assertThat(EncodingUtils.hexDecode("000FFF")).containsExactly(0, 15, 255);
        assertThatThrownBy(() -> EncodingUtils.hexDecode("abc")).isInstanceOf(IllegalArgumentException.class);
        assertThat(EncodingUtils.urlEncode("a b&c")).isEqualTo("a+b%26c");
        assertThat(EncodingUtils.urlDecode("a+b%26c")).isEqualTo("a b&c");
    }
}
