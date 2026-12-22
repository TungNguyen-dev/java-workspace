package tungnn.tutor.java.tool.citationcheck.verify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;
import tungnn.tutor.java.tool.citationcheck.model.Verification;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;
import tungnn.tutor.java.tool.citationcheck.reference.DoiUtils;

public class SourceVerifier {

    private static final String CROSSREF_WORKS = "https://api.crossref.org/works";
    private static final Pattern YEAR = Pattern.compile("\\b((?:19|20)\\d{2})\\b");

    private final HttpFetcher fetcher;
    private final ObjectMapper mapper = new ObjectMapper();

    public SourceVerifier(HttpFetcher fetcher) {
        this.fetcher = fetcher;
    }

    public Verification verify(ReferenceEntry entry) {
        try {
            if (entry.doi() != null) {
                return verifyDoi(entry, entry.doi());
            }
            if (entry.url() != null) {
                return verifyUrl(entry);
            }
            return verifySearch(entry);
        } catch (IOException e) {
            return result(
                    entry, VerifyStatus.UNVERIFIED, "n/a", false, "The source could not be reached: " + e.getMessage());
        }
    }

    private Verification verifyDoi(ReferenceEntry entry, String doi) throws IOException {
        var response = fetcher.get(CROSSREF_WORKS + "/" + encode(doi));
        var status = "HTTP " + response.status();
        if (response.status() == 404) {
            return result(entry, VerifyStatus.NG, status, false, "DOI not found in Crossref: " + doi);
        }
        if (response.status() != 200) {
            return result(entry, VerifyStatus.UNVERIFIED, status, false, "Crossref answered " + status);
        }
        return compare(entry, metadataOf(mapper.readTree(response.body()).path("message")), status, "");
    }

    private Verification verifyUrl(ReferenceEntry entry) throws IOException {
        var response = fetcher.get(entry.url());
        var status = "HTTP " + response.status();
        var code = response.status();
        if (code == 404 || code == 410) {
            return result(entry, VerifyStatus.NG, status, false, "The page does not exist (" + status + ")");
        }
        if (code == 401 || code == 403 || code == 429 || code >= 500) {
            return result(
                    entry,
                    VerifyStatus.UNVERIFIED,
                    status,
                    false,
                    "The page cannot be read automatically (" + status + ")");
        }
        if (code < 200 || code >= 300) {
            return result(entry, VerifyStatus.NG, status, false, "The page cannot be opened (" + status + ")");
        }
        var type = response.contentType() == null ? "" : response.contentType().toLowerCase(Locale.ROOT);
        if (!type.isEmpty() && !type.contains("html")) {
            return result(
                    entry,
                    VerifyStatus.UNVERIFIED,
                    status,
                    false,
                    "The page opened but is not an HTML page (" + type + ")");
        }
        var page = Jsoup.parse(response.body() == null ? "" : response.body());
        var pageDoi = meta(page, "citation_doi");
        if (pageDoi != null) {
            var doi = DoiUtils.findDoi(pageDoi);
            return verifyDoi(entry, doi != null ? doi : pageDoi.strip());
        }
        var title = meta(page, "citation_title");
        if (title == null) {
            title = meta(page, "og:title");
        }
        if (title == null) {
            title = page.title();
        }
        var date = firstNonNull(
                meta(page, "citation_publication_date"),
                meta(page, "citation_date"),
                meta(page, "citation_online_date"));
        var metadata = new SourceMetadata(title, yearOf(date), meta(page, "citation_author"));
        return compare(entry, metadata, status, "");
    }

    private Verification verifySearch(ReferenceEntry entry) throws IOException {
        var query = ((entry.authors() == null ? "" : entry.authors()) + " "
                        + (entry.title() == null ? "" : entry.title()))
                .strip();
        if (query.isEmpty()) {
            query = entry.raw();
        }
        var response = fetcher.get(CROSSREF_WORKS + "?rows=1&query.bibliographic=" + encode(query));
        var status = "HTTP " + response.status();
        if (response.status() != 200) {
            return result(
                    entry,
                    VerifyStatus.UNVERIFIED,
                    status,
                    false,
                    "No URL or DOI, and the Crossref search answered " + status);
        }
        var items = mapper.readTree(response.body()).path("message").path("items");
        if (!items.isArray() || items.isEmpty()) {
            return result(entry, VerifyStatus.NG, status, false, "No URL or DOI, and no source was found");
        }
        var best = metadataOf(items.get(0));
        var match = MetadataMatchUtils.match(entry, best);
        if (match.match()) {
            return result(
                    entry,
                    VerifyStatus.OK,
                    status,
                    true,
                    "No URL or DOI in the reference; found by Crossref search: " + best.title());
        }
        return result(
                entry,
                VerifyStatus.NG,
                status,
                false,
                "No URL or DOI, and the best Crossref hit does not match (" + match.reason() + ")");
    }

    private static Verification compare(ReferenceEntry entry, SourceMetadata metadata, String status, String note) {
        var match = MetadataMatchUtils.match(entry, metadata);
        return match.match()
                ? result(entry, VerifyStatus.OK, status, true, note)
                : result(entry, VerifyStatus.NG, status, false, match.reason());
    }

    private static SourceMetadata metadataOf(JsonNode work) {
        var title = work.path("title").path(0).asText("");
        var year = work.path("issued").path("date-parts").path(0).path(0);
        var author = work.path("author").path(0).path("family").asText(null);
        return new SourceMetadata(title, year.isInt() ? year.intValue() : null, author);
    }

    private static String meta(Document page, String name) {
        var element = page.selectFirst("meta[name=" + name + "], meta[property=" + name + "]");
        if (element == null) {
            return null;
        }
        var content = element.attr("content").strip();
        return content.isEmpty() ? null : content;
    }

    private static Integer yearOf(String date) {
        if (date == null) {
            return null;
        }
        var matcher = YEAR.matcher(date);
        return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
    }

    private static String firstNonNull(String... values) {
        for (var value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static Verification result(
            ReferenceEntry entry, VerifyStatus status, String httpStatus, boolean metadataMatch, String reason) {
        return new Verification(entry.key(), status, httpStatus, metadataMatch, reason);
    }
}
