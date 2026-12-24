package tungnn.tutor.java.foundation.string;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class StringUtilsTest {

    @Test
    void handlesBlankValues() {
        assertThat(StringUtils.isEmpty(null)).isTrue();
        assertThat(StringUtils.isBlank(" \t")).isTrue();
        assertThat(StringUtils.isNotBlank("a")).isTrue();
        assertThat(StringUtils.defaultIfBlank(" ", "d")).isEqualTo("d");
        assertThat(StringUtils.trimToNull("  ")).isNull();
        assertThat(StringUtils.trimToEmpty(null)).isEmpty();
    }

    @Test
    void truncatesOnCodePoints() {
        assertThat(StringUtils.truncate("abcdef", 5, "...")).isEqualTo("ab...");
        assertThat(StringUtils.truncate("abc", 3, "...")).isEqualTo("abc");
        assertThat(StringUtils.truncate("😀😀😀", 2, "")).isEqualTo("😀😀");
        assertThatThrownBy(() -> StringUtils.truncate("abc", 1, "...")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void transformsText() {
        assertThat(StringUtils.capitalize("abc")).isEqualTo("Abc");
        assertThat(StringUtils.uncapitalize("Abc")).isEqualTo("abc");
        assertThat(StringUtils.padLeft("7", 3, '0')).isEqualTo("007");
        assertThat(StringUtils.padRight("ab", 4, '.')).isEqualTo("ab..");
        assertThat(StringUtils.removeDiacritics("Đường đi Huế")).isEqualTo("Duong di Hue");
        assertThat(StringUtils.reverse("a😀b")).isEqualTo("b😀a");
    }

    @Test
    void convertsNamingStyles() {
        assertThat(StringUtils.toSnakeCase("parseHTTPResponse")).isEqualTo("parse_http_response");
        assertThat(StringUtils.toKebabCase("Hello  World_again")).isEqualTo("hello-world-again");
        assertThat(StringUtils.toCamelCase("user_first-name")).isEqualTo("userFirstName");
        assertThat(StringUtils.toCamelCase("__")).isEmpty();
    }

    @Test
    void joinsAndCounts() {
        assertThat(StringUtils.join(",", Arrays.asList("a", null, 1))).isEqualTo("a,1");
        assertThat(StringUtils.join(",", null)).isEmpty();
        assertThat(StringUtils.countMatches("aaaa", "aa")).isEqualTo(2);
        assertThat(StringUtils.countMatches("abc", "")).isZero();
    }

    @Test
    void truncateKeepsATextThatFitsEvenWhenShorterThanTheEllipsis() {
        assertThat(StringUtils.truncate("a", 2, "...")).isEqualTo("a");
    }
}
