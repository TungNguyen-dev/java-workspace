package tungnn.tutor.java.tool.tcmbooktrans.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class StepTest {

    @Test
    void shouldParseNamesIgnoringCaseAndSpaces() {
        assertThat(Step.parse(" CORRECT-TEXT, translate ,Export-Docx"))
                .containsExactlyInAnyOrder(Step.CORRECT_TEXT, Step.TRANSLATE, Step.EXPORT_DOCX);
    }

    @Test
    void shouldRunRefineTranslationBetweenTranslateAndFormat() {
        assertThat(Step.parse("refine-translation")).containsExactly(Step.REFINE_TRANSLATION);
        assertThat(Step.all())
                .doesNotContain(
                        Step.INGEST_DOCUMENT,
                        Step.READ_SOURCE,
                        Step.SCAN_SOURCE,
                        Step.LOCALIZE_HEADINGS,
                        Step.SCAN_TRANSLATION,
                        Step.VERIFY_DOSES);
        assertThat(Step.REFINE_TRANSLATION.ordinal()).isEqualTo(Step.LOCALIZE_HEADINGS.ordinal() + 1);
        assertThat(Step.LOCALIZE_HEADINGS.ordinal()).isEqualTo(Step.TRANSLATE.ordinal() + 1);
        assertThat(Step.FORMAT_FORMULAS.ordinal()).isEqualTo(Step.REFINE_TRANSLATION.ordinal() + 1);
    }

    @Test
    void shouldOnlyLetTheUserSelectTheStepsThatCanBeLeftOut() {
        assertThat(Step.all())
                .containsExactlyInAnyOrder(
                        Step.CORRECT_TEXT,
                        Step.REBUILD_STRUCTURE,
                        Step.TRANSLATE,
                        Step.REFINE_TRANSLATION,
                        Step.FORMAT_FORMULAS,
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
        for (var old : List.of("fix-ocr", "text-correct", "structure-source", "translate-segments", "format-translation", "run-auto-qa", "flag-source-issues", "polish-target", "export")) {
            assertThatThrownBy(() -> Step.parse(old))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown step '" + old + "'");
        }
    }

    @Test
    void shouldNumberTheOutputFilesFromTheIngestStep() {
        assertThat(Step.INGEST_DOCUMENT.filePrefix()).isEqualTo("00_");
        assertThat(Step.CORRECT_TEXT.outputName("md")).isEqualTo("02_correct_text.md");
        assertThat(Step.TRANSLATE.outputName("md")).isEqualTo("06_translate.md");
        assertThat(Step.EXPORT_DOCX.filePrefix()).isEqualTo("12_");
    }

    @Test
    void shouldKeepTheCacheNamespaceOfTheLlmStepsFromBeforeTheRename() {
        assertThat(Step.CORRECT_TEXT.cacheNamespace()).isEqualTo("text-correct");
        assertThat(Step.TRANSLATE.cacheNamespace()).isEqualTo("translate");
        assertThat(Step.REFINE_TRANSLATION.cacheNamespace()).isEqualTo("polish-target");
        assertThat(Step.FORMAT_FORMULAS.cacheNamespace()).isEqualTo("format-target");
    }

    @Test
    void shouldGroupTheStepsIntoStages() {
        assertThat(Step.INGEST_DOCUMENT.stage()).isEqualTo(Stage.INTAKE);
        assertThat(Step.READ_SOURCE.stage()).isEqualTo(Stage.INTAKE);
        assertThat(Step.CORRECT_TEXT.stage()).isEqualTo(Stage.PREPROCESS);
        assertThat(Step.TRANSLATE.stage()).isEqualTo(Stage.TRANSLATE);
        assertThat(Step.SCAN_TRANSLATION.stage()).isEqualTo(Stage.QA);
        assertThat(Step.VERIFY_DOSES.stage()).isEqualTo(Stage.QA);
        assertThat(Step.EXPORT_DOCX.stage()).isEqualTo(Stage.PUBLISH);
    }
}
