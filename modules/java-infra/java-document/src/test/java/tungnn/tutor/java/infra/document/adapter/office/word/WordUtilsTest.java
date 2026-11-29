package tungnn.tutor.java.infra.document.adapter.office.word;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

class WordUtilsTest {

    @Test
    void shouldKeepSurroundingWhitespaceOfRunsWhenApplyingTranslations() {
        try (var document = new XWPFDocument()) {
            var paragraph = document.createParagraph();
            paragraph.createRun().setText("Hello ");
            paragraph.createRun().setText("world");

            var runs = WordUtils.collectTextRuns(document, text -> !text.isEmpty());
            WordUtils.applyTranslations(runs, Map.of("Hello", "Xin chào", "world", "thế giới"));

            assertThat(paragraph.getText()).isEqualTo("Xin chào thế giới");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
