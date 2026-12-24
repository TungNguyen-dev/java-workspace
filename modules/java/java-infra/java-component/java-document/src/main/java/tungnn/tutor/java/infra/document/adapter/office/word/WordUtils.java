package tungnn.tutor.java.infra.document.adapter.office.word;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import tungnn.tutor.java.infra.document.adapter.office.OfficeContentCollectorUtils;

public final class WordUtils {
    private WordUtils() {}

    public static XWPFDocument readDocument(InputStream inputStream) throws IOException {
        return new XWPFDocument(inputStream);
    }

    public static void writeDocument(XWPFDocument document, OutputStream outputStream) throws IOException {
        document.write(outputStream);
    }

    public static Map<String, List<XWPFRun>> collectTextRuns(XWPFDocument document, Predicate<String> textPredicate) {
        var textToRuns = new LinkedHashMap<String, List<XWPFRun>>();
        for (var run : OfficeContentCollectorUtils.collectTextRuns(document)) {
            var text = normalize(run.getText(0));
            if (textPredicate.test(text)) {
                textToRuns.computeIfAbsent(text, ignored -> new ArrayList<>()).add(run);
            }
        }
        return textToRuns;
    }

    public static void applyTranslations(Map<String, List<XWPFRun>> textToRuns, Map<String, String> translations) {
        textToRuns.forEach((source, runs) -> {
            var translated = translations.get(source);
            if (translated != null) {
                runs.forEach(run -> run.setText(
                        OfficeContentCollectorUtils.keepSurroundingWhitespace(run.getText(0), translated), 0));
            }
        });
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip();
    }
}
