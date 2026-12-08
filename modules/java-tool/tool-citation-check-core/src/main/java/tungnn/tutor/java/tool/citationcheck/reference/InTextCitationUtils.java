package tungnn.tutor.java.tool.citationcheck.reference;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import tungnn.tutor.java.tool.citationcheck.model.CitationOccurrence;
import tungnn.tutor.java.tool.citationcheck.model.DocParagraph;
import tungnn.tutor.java.tool.citationcheck.model.ParsedReferences;

public final class InTextCitationUtils {

    private static final int CONTEXT_LENGTH = 200;
    private static final int MAX_RANGE = 100;
    private static final Pattern NUMERIC = Pattern.compile(
            "\\[(\\s*\\d{1,3}(?:\\s*[–—-]\\s*\\d{1,3})?(?:\\s*[,;]\\s*\\d{1,3}(?:\\s*[–—-]\\s*\\d{1,3})?)*\\s*)]");
    private static final Pattern PARENTHESES = Pattern.compile("\\(([^()]{3,300})\\)");
    private static final Pattern AUTHOR_YEAR = Pattern.compile(
            "^\\s*(\\p{Lu}[\\p{L}'’\\-]*)[^0-9]*?((?:19|20)\\d{2})[a-z]?\\s*$", Pattern.UNICODE_CASE);
    private static final Pattern RANGE = Pattern.compile("(\\d+)\\s*[–—-]\\s*(\\d+)");

    private InTextCitationUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static List<CitationOccurrence> extract(List<DocParagraph> paragraphs, ParsedReferences references) {
        var occurrences = new ArrayList<CitationOccurrence>();
        for (var paragraph : paragraphs) {
            if (references.covers(paragraph)) {
                continue;
            }
            var found = new ArrayList<Found>();
            var numeric = NUMERIC.matcher(paragraph.text());
            while (numeric.find()) {
                found.add(new Found(numeric.start(), numericKeys(numeric.group(1))));
            }
            var parentheses = PARENTHESES.matcher(paragraph.text());
            while (parentheses.find()) {
                var keys = authorYearKeys(parentheses.group(1));
                if (!keys.isEmpty()) {
                    found.add(new Found(parentheses.start(), keys));
                }
            }
            found.sort(Comparator.comparingInt(Found::start));
            for (var item : found) {
                var from = Math.max(0, item.start() - CONTEXT_LENGTH);
                occurrences.add(new CitationOccurrence(
                        item.keys(),
                        paragraph.index(),
                        paragraph.section(),
                        paragraph.text().substring(from, item.start())));
            }
        }
        return occurrences;
    }

    private static List<String> numericKeys(String inner) {
        var keys = new ArrayList<String>();
        for (var part : inner.split("[,;]")) {
            var range = RANGE.matcher(part.strip());
            if (range.matches()) {
                var from = Integer.parseInt(range.group(1));
                var to = Integer.parseInt(range.group(2));
                for (var n = from; n <= to && n - from < MAX_RANGE; n++) {
                    keys.add(String.valueOf(n));
                }
            } else if (!part.isBlank()) {
                keys.add(String.valueOf(Integer.parseInt(part.strip())));
            }
        }
        return keys;
    }

    private static List<String> authorYearKeys(String inner) {
        var keys = new ArrayList<String>();
        for (var part : inner.split(";")) {
            var matcher = AUTHOR_YEAR.matcher(part);
            if (matcher.matches()) {
                keys.add(ReferenceListUtils.authorYearKey(matcher.group(1), Integer.valueOf(matcher.group(2))));
            }
        }
        return keys;
    }

    private record Found(int start, List<String> keys) {}
}
