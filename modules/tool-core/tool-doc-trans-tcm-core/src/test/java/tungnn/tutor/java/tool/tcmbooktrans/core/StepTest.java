package tungnn.tutor.java.tool.tcmbooktrans.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class StepTest {

    @Test
    void shouldParseNamesIgnoringCaseAndSpaces() {
        assertThat(Step.parse(" CORRECT-TEXT, translate-segments ,Export-Docx"))
                .containsExactlyInAnyOrder(Step.CORRECT_TEXT, Step.TRANSLATE_SEGMENTS, Step.EXPORT_DOCX);
    }

    @Test
    void shouldRunRefineTranslationBetweenTranslateAndFormat() {
        assertThat(Step.parse("refine-translation")).containsExactly(Step.REFINE_TRANSLATION);
        assertThat(Step.all())
                .doesNotContain(
                        Step.INGEST_DOCUMENT, Step.FLAG_SOURCE_ISSUES, Step.RUN_AUTO_QA);
        assertThat(Step.REFINE_TRANSLATION.ordinal()).isEqualTo(Step.TRANSLATE_SEGMENTS.ordinal() + 1);
        assertThat(Step.FORMAT_TRANSLATION.ordinal()).isEqualTo(Step.REFINE_TRANSLATION.ordinal() + 1);
    }

    @Test
    void shouldOnlyLetTheUserSelectTheStepsThatCanBeLeftOut() {
        assertThat(Step.all())
                .containsExactlyInAnyOrder(
                        Step.CORRECT_TEXT,
                        Step.REBUILD_STRUCTURE,
                        Step.TRANSLATE_SEGMENTS,
                        Step.REFINE_TRANSLATION,
                        Step.FORMAT_TRANSLATION,
                        Step.EXPORT_DOCX);
    }

    @Test
    void shouldRejectTheNamesWithMarkdownInThem() {
        for (var old : List.of("clean-markdown", "convert-to-markdown", "convert-from-markdown")) {
            assertThatThrownBy(() -> Step.parse(old)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void shouldAlwaysRunTheGlossaryAndNotAllowSelectingIt() {
        assertThat(Step.all()).doesNotContain(Step.LOAD_GLOSSARY);
        assertThatThrownBy(() -> Step.parse("load-glossary")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectAnUnknownStepAndListTheValidOnes() {
        assertThatThrownBy(() -> Step.parse("correct-text,dich"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'dich'")
                .hasMessageContaining("rebuild-structure");
    }

    @Test
    void shouldRejectAnEmptyList() {
        assertThatThrownBy(() -> Step.parse(" , ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Step.parse(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectTheNamesUsedBeforeTheRename() {
        for (var old : List.of("fix-ocr", "text-correct", "structure-source", "translate", "polish-target", "export")) {
            assertThatThrownBy(() -> Step.parse(old))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown step '" + old + "'");
        }
    }

    @Test
    void shouldNumberTheOutputFilesFromTheIngestStep() {
        assertThat(Step.INGEST_DOCUMENT.filePrefix()).isEqualTo("00_");
        assertThat(Step.CORRECT_TEXT.outputName("md")).isEqualTo("01_correct_text.md");
        assertThat(Step.TRANSLATE_SEGMENTS.outputName("md")).isEqualTo("05_translate_segments.md");
        assertThat(Step.EXPORT_DOCX.filePrefix()).isEqualTo("09_");
    }

    @Test
    void shouldKeepTheCacheNamespaceOfTheLlmStepsFromBeforeTheRename() {
        assertThat(Step.CORRECT_TEXT.cacheNamespace()).isEqualTo("text-correct");
        assertThat(Step.TRANSLATE_SEGMENTS.cacheNamespace()).isEqualTo("translate");
        assertThat(Step.REFINE_TRANSLATION.cacheNamespace()).isEqualTo("polish-target");
        assertThat(Step.FORMAT_TRANSLATION.cacheNamespace()).isEqualTo("format-target");
    }

    @Test
    void shouldGroupTheStepsIntoStages() {
        assertThat(Step.INGEST_DOCUMENT.stage()).isEqualTo(Stage.INTAKE);
        assertThat(Step.CORRECT_TEXT.stage()).isEqualTo(Stage.PREPROCESS);
        assertThat(Step.TRANSLATE_SEGMENTS.stage()).isEqualTo(Stage.TRANSLATE);
        assertThat(Step.RUN_AUTO_QA.stage()).isEqualTo(Stage.QA);
        assertThat(Step.EXPORT_DOCX.stage()).isEqualTo(Stage.PUBLISH);
    }
}
