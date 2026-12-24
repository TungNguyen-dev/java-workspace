package tungnn.tutor.java.tool.citationcheck.reference;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import tungnn.tutor.java.tool.citationcheck.model.DocParagraph;
import tungnn.tutor.java.tool.citationcheck.model.ParsedReferences;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;

public final class ReferenceListUtils {

    private static final Pattern HEADING = Pattern.compile(
            "^(?:\\d+[.)]?\\s*)?(?:danh mục )?(?:tài liệu tham khảo|references?|bibliography|参考文献)\\s*:?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern MARKER = Pattern.compile("^\\s*(?:\\[(\\d{1,3})]|(\\d{1,3})[.)])\\s*");
    private static final Pattern YEAR = Pattern.compile("\\b((?:19|20)\\d{2})[a-z]?\\b");
    private static final Pattern YEAR_SEGMENT = Pattern.compile("^\\(?(?:19|20)\\d{2}[a-z]?\\)?[.,]?$");

    private ReferenceListUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static ParsedReferences parse(List<DocParagraph> paragraphs) {
        DocParagraph heading = null;
        for (var paragraph : paragraphs) {
            if (HEADING.matcher(paragraph.text().replaceFirst("^#+\\s*", "").strip())
                    .matches()) {
                heading = paragraph;
            }
        }
        if (heading == null) {
            return ParsedReferences.NONE;
        }
        var entries = new ArrayList<ReferenceEntry>();
        for (var paragraph : paragraphs) {
            if (paragraph.index() > heading.index() && paragraph.section().equals(heading.section())) {
                entries.add(parseEntry(paragraph.text()));
            }
        }
        return new ParsedReferences(heading.index(), heading.section(), List.copyOf(entries));
    }

    public static String authorYearKey(String authors, Integer year) {
        var surname = authors == null ? "" : authors.strip().split("[\\s,]+")[0];
        return surname + ", " + (year == null ? "n.d." : year.toString());
    }

    static ReferenceEntry parseEntry(String raw) {
        var body = raw;
        String number = null;
        var marker = MARKER.matcher(raw);
        if (marker.find()) {
            number = marker.group(1) != null ? marker.group(1) : marker.group(2);
            body = raw.substring(marker.end());
        }
        var doi = DoiUtils.findDoi(body);
        var url = DoiUtils.findUrl(body);
        var clean = DoiUtils.stripLinks(body);

        var yearMatcher = YEAR.matcher(clean);
        Integer year = yearMatcher.find() ? Integer.valueOf(yearMatcher.group(1)) : null;

        var segments = splitSegments(clean);
        var titleIndex = 1;
        for (var i = 0; i < Math.min(segments.size(), 4); i++) {
            if (YEAR_SEGMENT.matcher(segments.get(i)).matches()) {
                titleIndex = i + 1;
                break;
            }
        }
        var authorSegments = titleIndex > 1 && titleIndex - 1 <= segments.size()
                ? segments.subList(0, titleIndex - 1)
                : segments.subList(0, Math.min(1, segments.size()));
        var authors = String.join(". ", authorSegments);
        var title = titleIndex < segments.size() ? segments.get(titleIndex) : "";
        var source = titleIndex + 1 < segments.size() ? segments.get(titleIndex + 1) : "";

        var key = number != null ? number : authorYearKey(authors, year);
        return new ReferenceEntry(key, raw, authors, year, title, source, doi, url);
    }

    private static List<String> splitSegments(String text) {
        var segments = new ArrayList<String>();
        for (var part : text.split("\\.\\s+")) {
            var segment = part.strip().replaceAll("[.,;]+$", "").strip();
            if (!segment.isEmpty()) {
                segments.add(segment);
            }
        }
        return segments;
    }
}
