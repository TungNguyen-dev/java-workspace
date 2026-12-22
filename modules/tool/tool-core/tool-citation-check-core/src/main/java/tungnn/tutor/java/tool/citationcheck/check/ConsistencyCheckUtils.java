package tungnn.tutor.java.tool.citationcheck.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import tungnn.tutor.java.tool.citationcheck.model.CitationOccurrence;
import tungnn.tutor.java.tool.citationcheck.model.InternalIssue;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;
import tungnn.tutor.java.tool.citationcheck.reference.DoiUtils;

public final class ConsistencyCheckUtils {

    public static final String NO_REFERENCE_LIST = "NO_REFERENCE_LIST";
    public static final String UNKNOWN_CITATION = "UNKNOWN_CITATION";
    public static final String UNCITED_REFERENCE = "UNCITED_REFERENCE";
    public static final String DUPLICATE_NUMBER = "DUPLICATE_NUMBER";
    public static final String NUMBERING_GAP = "NUMBERING_GAP";
    public static final String ORDER = "ORDER";
    public static final String MISSING_FIELD = "MISSING_FIELD";
    public static final String DOI_URL_MISMATCH = "DOI_URL_MISMATCH";

    private ConsistencyCheckUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static List<InternalIssue> check(List<ReferenceEntry> entries, List<CitationOccurrence> occurrences) {
        var issues = new ArrayList<InternalIssue>();
        if (entries.isEmpty()) {
            issues.add(new InternalIssue(NO_REFERENCE_LIST, "", "No reference list heading with entries was found"));
        }
        var listed = keySet(entries.stream().map(ReferenceEntry::key).toList());
        var cited = keySet(occurrences.stream()
                .flatMap(occurrence -> occurrence.keys().stream())
                .toList());

        if (!entries.isEmpty()) {
            for (var key : cited) {
                if (!listed.contains(key)) {
                    issues.add(new InternalIssue(
                            UNKNOWN_CITATION, key, "Cited in the text but missing from the reference list"));
                }
            }
            for (var entry : entries) {
                if (!cited.contains(entry.key())) {
                    issues.add(new InternalIssue(UNCITED_REFERENCE, entry.key(), "Listed but never cited in the text"));
                }
            }
        }
        checkNumbering(entries, occurrences, issues);
        for (var entry : entries) {
            checkFields(entry, issues);
        }
        return issues;
    }

    private static void checkNumbering(
            List<ReferenceEntry> entries, List<CitationOccurrence> occurrences, List<InternalIssue> issues) {
        if (entries.isEmpty() || !entries.stream().allMatch(entry -> entry.key().matches("\\d+"))) {
            return;
        }
        var seen = new TreeSet<Integer>();
        for (var entry : entries) {
            var number = Integer.parseInt(entry.key());
            if (!seen.add(number)) {
                issues.add(new InternalIssue(
                        DUPLICATE_NUMBER, entry.key(), "The reference number is used more than once"));
            }
        }
        for (var expected = 1; expected < seen.last(); expected++) {
            if (!seen.contains(expected)) {
                issues.add(new InternalIssue(NUMBERING_GAP, String.valueOf(expected), "No reference with this number"));
            }
        }
        var highest = 0;
        var firstSeen = new TreeSet<Integer>();
        for (var occurrence : occurrences) {
            for (var key : occurrence.keys()) {
                if (!key.matches("\\d+")) {
                    continue;
                }
                var number = Integer.parseInt(key);
                if (firstSeen.add(number)) {
                    if (number < highest) {
                        issues.add(new InternalIssue(
                                ORDER,
                                key,
                                "First cited after reference " + highest
                                        + ", so the numbering does not follow citation order"));
                    }
                    highest = Math.max(highest, number);
                }
            }
        }
    }

    private static void checkFields(ReferenceEntry entry, List<InternalIssue> issues) {
        var missing = new ArrayList<String>();
        if (entry.year() == null) {
            missing.add("year");
        }
        if (entry.title() == null || entry.title().isBlank()) {
            missing.add("title");
        }
        if (entry.source() == null || entry.source().isBlank()) {
            missing.add("source");
        }
        if (!missing.isEmpty()) {
            issues.add(new InternalIssue(MISSING_FIELD, entry.key(), "Missing: " + String.join(", ", missing)));
        }
        // A publisher URL rarely contains its DOI, so only a different DOI inside the URL is a conflict
        if (entry.doi() != null && entry.url() != null) {
            var urlDoi = DoiUtils.findDoi(entry.url());
            if (urlDoi != null && !urlDoi.equalsIgnoreCase(entry.doi())) {
                issues.add(new InternalIssue(
                        DOI_URL_MISMATCH,
                        entry.key(),
                        "The DOI " + entry.doi() + " differs from the DOI in the URL " + urlDoi));
            }
        }
    }

    private static Set<String> keySet(List<String> keys) {
        var set = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        set.addAll(keys);
        return set;
    }
}
