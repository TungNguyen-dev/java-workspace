package tungnn.tutor.java.tool.citationcheck.reference;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DoiUtilsTest {

    @Test
    void stripsTrailingPunctuationFromDoi() {
        assertThat(DoiUtils.findDoi("Lancet. 2020;5:1-3. doi:10.1016/S0140-6736(20)30183-5."))
                .isEqualTo("10.1016/S0140-6736(20)30183-5");
        assertThat(DoiUtils.findDoi("see [10.1000/abc123]")).isEqualTo("10.1000/abc123");
    }

    @Test
    void readsDoiFromDoiOrgLinksAndIgnoresThemAsUrls() {
        var text = "Title. https://doi.org/10.1000/xyz789";
        assertThat(DoiUtils.findDoi(text)).isEqualTo("10.1000/xyz789");
        assertThat(DoiUtils.findUrl(text)).isNull();
        assertThat(DoiUtils.findUrl("Title. https://example.org/paper.html."))
                .isEqualTo("https://example.org/paper.html");
    }

    @Test
    void stripsLinksAndDoiLabels() {
        assertThat(DoiUtils.stripLinks("Smith J. Title. doi: 10.1000/abc https://x.org/a"))
                .isEqualTo("Smith J. Title.");
    }
}
