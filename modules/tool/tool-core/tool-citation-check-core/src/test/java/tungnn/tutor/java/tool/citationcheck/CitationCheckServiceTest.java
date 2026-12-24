package tungnn.tutor.java.tool.citationcheck;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;
import tungnn.tutor.java.tool.citationcheck.verify.HttpFetcher;
import tungnn.tutor.java.tool.citationcheck.verify.SourceVerifier;

class CitationCheckServiceTest {

    private static final String DOCUMENT = """
        # Body

        Milk stasis is common [1]. Another claim [2].

        # References

        1. Nguyen A. Milk duct obstruction in lactation. J Obstet. 2020;5:1-3. doi:10.1000/abc.

        2. Lee K. Second paper. J Care. 2019;1:1-2. doi:10.1000/missing.
        """;

    @Test
    void checksAWholeMarkdownDocumentOnline() throws IOException {
        var verifier = new SourceVerifier(url -> {
            if (url.endsWith("10.1000%2Fabc")) {
                return new HttpFetcher.HttpResult(
                        200,
                        "{\"message\":{\"title\":[\"Milk duct obstruction in"
                                + " lactation\"],\"issued\":{\"date-parts\":[[2020]]},\"author\":[{\"family\":\"Nguyen\"}]}}",
                        url);
            }
            return new HttpFetcher.HttpResult(404, "", url);
        });

        var report =
                new CitationCheckService(verifier, 0).check("doc.md", DOCUMENT.getBytes(StandardCharsets.UTF_8), true);

        assertThat(report.references()).hasSize(2);
        assertThat(report.occurrences()).hasSize(2);
        assertThat(report.issues()).isEmpty();
        assertThat(report.count(VerifyStatus.OK)).isEqualTo(1);
        assertThat(report.count(VerifyStatus.NG)).isEqualTo(1);
    }

    @Test
    void offlineSkipsVerification() throws IOException {
        var report = new CitationCheckService(
                        new SourceVerifier(url -> {
                            throw new IOException("offline");
                        }),
                        0)
                .check("doc.md", DOCUMENT.getBytes(StandardCharsets.UTF_8), false);

        assertThat(report.verifications()).isEmpty();
        assertThat(report.online()).isFalse();
    }

    @Test
    void numberedListIgnoresAuthorYearLookalikesInTheBody() throws IOException {
        var document = """
            # Body

            Vietnam has data (Việt Nam, 2020) and (WHO, 2021). A claim [1].

            # References

            1. Nguyen A. Milk duct obstruction in lactation. J Obstet. 2020;5:1-3.
            2. Lee K. Second paper. J Care. 2019;1:1-2.
            """;

        var report = new CitationCheckService(
                        new SourceVerifier(url -> {
                            throw new IOException("offline");
                        }),
                        0)
                .check("doc.md", document.getBytes(StandardCharsets.UTF_8), false);

        assertThat(report.references()).hasSize(2);
        assertThat(report.occurrences()).hasSize(1);
        assertThat(report.issues()).extracting("type").doesNotContain("UNKNOWN_CITATION");
    }
}
