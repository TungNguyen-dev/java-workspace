package tungnn.tutor.java.tool.citationcheck.document;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHyperlinkRun;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import tungnn.tutor.java.infra.document.adapter.office.OfficeContentCollectorUtils;
import tungnn.tutor.java.tool.citationcheck.model.DocParagraph;

public final class CitationDocumentUtils {

    private static final String FOOTNOTES_SECTION = "Footnotes";
    private static final Pattern LIST_ITEM = Pattern.compile("^\\s*(?:\\d{1,3}[.)]|\\[\\d{1,3}]|[-*+])\\s+");

    private CitationDocumentUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static List<DocParagraph> read(String filename, byte[] content) throws IOException {
        var lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".docx")) {
            return readDocx(content);
        }
        if (lower.endsWith(".md") || lower.endsWith(".markdown") || lower.endsWith(".txt")) {
            return readText(new String(content, StandardCharsets.UTF_8));
        }
        throw new IllegalArgumentException(
                "Unsupported file '" + filename + "'. Supported: .docx, .md, .markdown, .txt");
    }

    private static List<DocParagraph> readDocx(byte[] content) throws IOException {
        try (var document = new XWPFDocument(new ByteArrayInputStream(content))) {
            var paragraphs = new ArrayList<DocParagraph>();
            var section = "";
            for (var paragraph : OfficeContentCollectorUtils.collectParagraphs(document)) {
                var text = textOf(document, paragraph).strip();
                if (text.isEmpty()) {
                    continue;
                }
                if (isHeading(paragraph)) {
                    section = text;
                }
                paragraphs.add(new DocParagraph(paragraphs.size(), section, text));
            }
            for (var footnote : document.getFootnotes()) {
                for (var paragraph : footnote.getParagraphs()) {
                    var text = textOf(document, paragraph).strip();
                    if (!text.isEmpty()) {
                        paragraphs.add(new DocParagraph(paragraphs.size(), FOOTNOTES_SECTION, text));
                    }
                }
            }
            return paragraphs;
        }
    }

    private static boolean isHeading(XWPFParagraph paragraph) {
        return paragraph.getStyle() != null
                && paragraph.getStyle().toLowerCase(Locale.ROOT).contains("heading");
    }

    private static String textOf(XWPFDocument document, XWPFParagraph paragraph) {
        var text = new StringBuilder(paragraph.getText() == null ? "" : paragraph.getText());
        for (var run : paragraph.getRuns()) {
            if (run instanceof XWPFHyperlinkRun hyperlinkRun) {
                var link = hyperlinkRun.getHyperlink(document);
                // A hyperlink keeps its target in the relationships, not in the visible text
                if (link != null && link.getURL() != null && !text.toString().contains(link.getURL())) {
                    text.append(' ').append(link.getURL());
                }
            }
        }
        return text.toString();
    }

    private static List<DocParagraph> readText(String content) {
        var paragraphs = new ArrayList<DocParagraph>();
        var current = new StringBuilder();
        var section = "";
        for (var line : content.split("\\R", -1)) {
            if (line.isBlank()) {
                section = flush(paragraphs, current, section);
            } else if (line.startsWith("#")) {
                flush(paragraphs, current, section);
                section = line.replaceFirst("^#+\\s*", "").strip();
                paragraphs.add(new DocParagraph(paragraphs.size(), section, section));
            } else {
                if (LIST_ITEM.matcher(line).find()) {
                    flush(paragraphs, current, section);
                }
                current.append(current.isEmpty() ? "" : " ").append(line.strip());
            }
        }
        flush(paragraphs, current, section);
        return paragraphs;
    }

    private static String flush(List<DocParagraph> paragraphs, StringBuilder current, String section) {
        if (!current.isEmpty()) {
            paragraphs.add(new DocParagraph(paragraphs.size(), section, current.toString()));
            current.setLength(0);
        }
        return section;
    }
}
