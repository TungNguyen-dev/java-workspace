package tungnn.tutor.java.foundation.regex;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RegexUtilsTest {

    private static final String DATE = "(?<year>\\d{4})-(?<month>\\d{2})";

    @Test
    void matchesAndFinds() {
        assertThat(RegexUtils.matches("2026-01", DATE)).isTrue();
        assertThat(RegexUtils.matches(null, DATE)).isFalse();
        assertThat(RegexUtils.find("on 2026-01.", DATE)).contains("2026-01");
        assertThat(RegexUtils.find("none", DATE)).isEmpty();
        assertThat(RegexUtils.findAll("a1b22", "\\d+")).containsExactly("1", "22");
        assertThat(RegexUtils.pattern(DATE)).isSameAs(RegexUtils.pattern(DATE));
    }

    @Test
    void extractsGroups() {
        assertThat(RegexUtils.group("2026-01", DATE, 1)).contains("2026");
        assertThat(RegexUtils.group("2026-01", DATE, "month")).contains("01");
        assertThat(RegexUtils.groups("ac", "a(b)?(c)")).containsExactly(null, "c");
        assertThat(RegexUtils.namedGroups("2026-01", DATE))
                .containsEntry("year", "2026")
                .containsEntry("month", "01");
        assertThat(RegexUtils.namedGroups("x", DATE)).isEmpty();
    }

    @Test
    void replacesSplitsAndQuotes() {
        assertThat(RegexUtils.replaceAll("a1", "\\d", match -> "$" + match.group()))
                .isEqualTo("a$1");
        assertThat(RegexUtils.split(",a,,b,", ",")).containsExactly("a", "b");
        assertThat(RegexUtils.matches("a.b", RegexUtils.quote("a.b"))).isTrue();
        assertThat(RegexUtils.matches("axb", RegexUtils.quote("a.b"))).isFalse();
    }
}
