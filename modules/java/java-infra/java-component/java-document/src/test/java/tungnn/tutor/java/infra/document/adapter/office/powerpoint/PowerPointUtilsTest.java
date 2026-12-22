package tungnn.tutor.java.infra.document.adapter.office.powerpoint;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.junit.jupiter.api.Test;

class PowerPointUtilsTest {

    @Test
    void shouldKeepSurroundingWhitespaceOfRunsWhenApplyingTranslations() throws Exception {
        try (var slideShow = new XMLSlideShow()) {
            var box = slideShow.createSlide().createTextBox();
            var paragraph = box.addNewTextParagraph();
            paragraph.addNewTextRun().setText("Hello ");
            paragraph.addNewTextRun().setText("world");

            var runs = PowerPointUtils.collectTextRuns(slideShow, text -> !text.isEmpty());
            PowerPointUtils.applyTranslations(runs, Map.of("Hello", "Xin chào", "world", "thế giới"));

            assertThat(box.getText()).isEqualTo("Xin chào thế giới");
        }
    }

    @Test
    void shouldCollectOnlySlideTextAndNotNotesMastersOrLayouts() throws Exception {
        try (var slideShow = new XMLSlideShow()) {
            var slide = slideShow.createSlide();
            var paragraph = slide.createTextBox().addNewTextParagraph();
            paragraph.addNewTextRun().setText("Hello ");
            paragraph.addNewTextRun().setText("world");
            for (var shape : slideShow.getNotesSlide(slide).getShapes()) {
                if (shape instanceof org.apache.poi.xslf.usermodel.XSLFTextShape textShape) {
                    textShape.setText("speaker note");
                }
            }

            var runs = PowerPointUtils.collectTextRuns(slideShow, text -> !text.isEmpty());

            assertThat(runs.keySet()).containsExactlyInAnyOrder("Hello", "world");
        }
    }
}
