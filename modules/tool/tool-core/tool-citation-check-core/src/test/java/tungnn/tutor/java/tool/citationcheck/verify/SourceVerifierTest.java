package tungnn.tutor.java.tool.citationcheck.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;

class SourceVerifierTest {

    private static final String WORK = """
        {"message":{"title":["Milk duct obstruction in lactation"],"issued":{"date-parts":[[2020,3]]},
        "author":[{"family":"Nguyen"}]}}
        """;

    private final Map<String, HttpFetcher.HttpResult> responses = new HashMap<>();
    private final SourceVerifier verifier = new SourceVerifier(url -> {
        for (var response : responses.entrySet()) {
            if (url.startsWith(response.getKey())) {
                return response.getValue();
            }
        }
        throw new IOException("no route to " + url);
    });

    private static ReferenceEntry entry(String doi, String url, String title, Integer year) {
        return new ReferenceEntry("1", "raw", "Nguyen A", year, title, "J Obstet", doi, url);
    }

    @Test
    void doiThatMatchesIsOk() {
        responses.put("https://api.crossref.org/works/10.1000%2Fabc", new HttpFetcher.HttpResult(200, WORK, ""));

        var result = verifier.verify(entry("10.1000/abc", null, "Milk duct obstruction in lactation", 2020));

        assertThat(result.status()).isEqualTo(VerifyStatus.OK);
        assertThat(result.metadataMatch()).isTrue();
    }

    @Test
    void doiWithDifferentYearIsNg() {
        responses.put("https://api.crossref.org/works/10.1000%2Fabc", new HttpFetcher.HttpResult(200, WORK, ""));

        var result = verifier.verify(entry("10.1000/abc", null, "Milk duct obstruction in lactation", 2018));

        assertThat(result.status()).isEqualTo(VerifyStatus.NG);
        assertThat(result.reason()).contains("year differs");
    }

    @Test
    void unknownDoiIsNg() {
        responses.put("https://api.crossref.org/works/", new HttpFetcher.HttpResult(404, "", ""));

        var result = verifier.verify(entry("10.1000/nope", null, "Anything", 2020));

        assertThat(result.status()).isEqualTo(VerifyStatus.NG);
        assertThat(result.httpStatus()).isEqualTo("HTTP 404");
    }

    @Test
    void searchHitThatDoesNotMatchIsNg() {
        responses.put(
                "https://api.crossref.org/works?",
                new HttpFetcher.HttpResult(
                        200,
                        "{\"message\":{\"items\":["
                                + WORK.substring(WORK.indexOf("{\"title")).replaceFirst("\\}\\}\\s*$", "}") + "]}}",
                        ""));

        var result = verifier.verify(entry(null, null, "A completely different topic about bones", 2020));

        assertThat(result.status()).isEqualTo(VerifyStatus.NG);
        assertThat(result.reason()).contains("No URL or DOI");
    }

    @Test
    void searchHitThatMatchesIsOk() {
        responses.put(
                "https://api.crossref.org/works?",
                new HttpFetcher.HttpResult(
                        200,
                        "{\"message\":{\"items\":["
                                + WORK.substring(WORK.indexOf("{\"title")).replaceFirst("\\}\\}\\s*$", "}") + "]}}",
                        ""));

        var result = verifier.verify(entry(null, null, "Milk duct obstruction in lactation", 2020));

        assertThat(result.status()).isEqualTo(VerifyStatus.OK);
    }

    @Test
    void pageWithCitationMetaIsComparedByItsOwnMetadata() {
        var html = """
            <html><head><title>Site</title>
            <meta name="citation_title" content="Milk duct obstruction in lactation">
            <meta name="citation_publication_date" content="2020/03/01">
            <meta name="citation_author" content="Nguyen, A"></head></html>
            """;
        responses.put("https://example.org/paper", new HttpFetcher.HttpResult(200, html, "https://example.org/paper"));

        var result =
                verifier.verify(entry(null, "https://example.org/paper", "Milk duct obstruction in lactation", 2020));

        assertThat(result.status()).isEqualTo(VerifyStatus.OK);
    }

    @Test
    void nonHtmlPageIsUnverifiedNotNg() {
        responses.put(
                "https://example.org/guide.pdf",
                new HttpFetcher.HttpResult(200, "%PDF", "https://example.org/guide.pdf", "application/pdf"));

        var result = verifier.verify(entry(null, "https://example.org/guide.pdf", "Guideline", 2020));

        assertThat(result.status()).isEqualTo(VerifyStatus.UNVERIFIED);
        assertThat(result.reason()).contains("application/pdf");
    }

    @Test
    void blockedPageIsUnverifiedAndMissingPageIsNg() {
        responses.put("https://blocked.org", new HttpFetcher.HttpResult(403, "", ""));
        responses.put("https://gone.org", new HttpFetcher.HttpResult(404, "", ""));

        assertThat(verifier.verify(entry(null, "https://blocked.org/a", "T", 2020))
                        .status())
                .isEqualTo(VerifyStatus.UNVERIFIED);
        assertThat(verifier.verify(entry(null, "https://gone.org/a", "T", 2020)).status())
                .isEqualTo(VerifyStatus.NG);
        assertThat(verifier.verify(entry(null, "https://unreachable.org/a", "T", 2020))
                        .status())
                .isEqualTo(VerifyStatus.UNVERIFIED);
    }
}
