package tungnn.tutor.java.infra.document.adapter.office.powerpoint;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import tungnn.tutor.java.infra.document.adapter.office.OfficeContentCollectorUtils;

public final class PowerPointUtils {
    private PowerPointUtils() {}

    public static XMLSlideShow readPresentation(InputStream inputStream) throws IOException {
        return new XMLSlideShow(inputStream);
    }

    public static void writePresentation(XMLSlideShow presentation, OutputStream outputStream) throws IOException {
        presentation.write(outputStream);
    }

    public static Map<String, List<XSLFTextRun>> collectTextRuns(
            XMLSlideShow presentation, Predicate<String> textPredicate) {
        var textToRuns = new LinkedHashMap<String, List<XSLFTextRun>>();
        var textShapes = new ArrayList<XSLFTextShape>(OfficeContentCollectorUtils.collectSlideTextShapes(presentation));
        textShapes.addAll(OfficeContentCollectorUtils.collectSlideTableCells(presentation));
        for (var textShape : textShapes) {
            for (var paragraph : textShape.getTextParagraphs()) {
                for (var run : paragraph.getTextRuns()) {
                    var text = normalize(run.getRawText());
                    if (textPredicate.test(text)) {
                        textToRuns
                                .computeIfAbsent(text, ignored -> new ArrayList<>())
                                .add(run);
                    }
                }
            }
        }
        return textToRuns;
    }

    public static void applyTranslations(Map<String, List<XSLFTextRun>> textToRuns, Map<String, String> translations) {
        textToRuns.forEach((source, runs) -> {
            var translated = translations.get(source);
            if (translated != null) {
                runs.forEach(run -> run.setText(
                        OfficeContentCollectorUtils.keepSurroundingWhitespace(run.getRawText(), translated)));
            }
        });
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip();
    }
}
