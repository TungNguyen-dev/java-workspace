package tungnn.tutor.java.tool.citationcheck.check;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.model.CitationOccurrence;
import tungnn.tutor.java.tool.citationcheck.model.InternalIssue;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;

class ConsistencyCheckUtilsTest {

    private static ReferenceEntry entry(String key, String doi, String url) {
        return new ReferenceEntry(key, "raw " + key, "Smith", 2020, "A title", "A journal", doi, url);
    }

    private static CitationOccurrence cite(String... keys) {
        return new CitationOccurrence(List.of(keys), 0, "Body", "");
    }

    private static List<String> types(List<InternalIssue> issues) {
        return issues.stream().map(InternalIssue::type).toList();
    }

    @Test
    void reportsUnknownUncitedAndGaps() {
        var issues = ConsistencyCheckUtils.check(
                List.of(entry("1", null, null), entry("3", null, null)), List.of(cite("1"), cite("2")));

        assertThat(types(issues))
                .contains(
                        ConsistencyCheckUtils.UNKNOWN_CITATION,
                        ConsistencyCheckUtils.UNCITED_REFERENCE,
                        ConsistencyCheckUtils.NUMBERING_GAP);
        assertThat(issues)
                .anyMatch(i -> i.type().equals(ConsistencyCheckUtils.UNKNOWN_CITATION)
                        && i.key().equals("2"));
        assertThat(issues)
                .anyMatch(i -> i.type().equals(ConsistencyCheckUtils.UNCITED_REFERENCE)
                        && i.key().equals("3"));
    }

    @Test
    void reportsOutOfOrderFirstCitation() {
        var issues = ConsistencyCheckUtils.check(
                List.of(entry("1", null, null), entry("2", null, null)), List.of(cite("2"), cite("1")));

        assertThat(types(issues)).contains(ConsistencyCheckUtils.ORDER);
    }

    @Test
    void reportsMissingFieldsAndConflictingDois() {
        var bare = new ReferenceEntry("1", "raw", "", null, "", "", null, null);
        var conflicting = entry("2", "10.1000/aaa", "https://pub.org/article/10.1000/bbb");

        var issues = ConsistencyCheckUtils.check(List.of(bare, conflicting), List.of(cite("1", "2")));

        assertThat(issues)
                .anyMatch(i -> i.type().equals(ConsistencyCheckUtils.MISSING_FIELD)
                        && i.detail().contains("year"));
        assertThat(types(issues)).contains(ConsistencyCheckUtils.DOI_URL_MISMATCH);
    }

    @Test
    void publisherUrlWithoutDoiIsNotAConflict() {
        var issues = ConsistencyCheckUtils.check(
                List.of(entry("1", "10.1000/aaa", "https://pub.org/article/42")), List.of(cite("1")));

        assertThat(issues).isEmpty();
    }

    @Test
    void reportsMissingReferenceList() {
        assertThat(types(ConsistencyCheckUtils.check(List.of(), List.of(cite("1")))))
                .containsExactly(ConsistencyCheckUtils.NO_REFERENCE_LIST);
    }
}
