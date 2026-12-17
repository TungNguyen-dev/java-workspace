package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class StepIdTest {

    @Test
    void shouldParseNamesIgnoringCaseAndSpaces() {
        assertThat(StepId.parse(" CORRECT-TEXT, translate ,Export-Docx"))
                .containsExactlyInAnyOrder(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.EXPORT_DOCX);
    }

    @Test
    void shouldRunRefineTranslationBetweenTranslateAndFormat() {
        assertThat(StepId.parse("refine-translation")).containsExactly(StepId.REFINE_TRANSLATION);
        assertThat(StepId.all())
                .doesNotContain(
                        StepId.INGEST_DOCUMENT,
                        StepId.READ_SOURCE,
                        StepId.SCAN_SOURCE,
                        StepId.LOCALIZE_HEADINGS,
                        StepId.SCAN_TRANSLATION,
                        StepId.VERIFY_DOSES);
        assertThat(StepId.REFINE_TRANSLATION.ordinal()).isEqualTo(StepId.LOCALIZE_HEADINGS.ordinal() + 1);
        assertThat(StepId.LOCALIZE_HEADINGS.ordinal()).isEqualTo(StepId.TRANSLATE.ordinal() + 1);
        assertThat(StepId.FORMAT_FORMULAS.ordinal()).isEqualTo(StepId.REFINE_TRANSLATION.ordinal() + 1);
    }

    @Test
    void shouldOnlyLetTheUserSelectTheStepsThatCanBeLeftOut() {
        assertThat(StepId.all())
                .containsExactlyInAnyOrder(
                        StepId.CORRECT_TEXT,
                        StepId.REBUILD_STRUCTURE,
                        StepId.TRANSLATE,
                        StepId.REFINE_TRANSLATION,
                        StepId.FORMAT_FORMULAS,
                        StepId.EXPORT_DOCX);
    }

    @Test
    void shouldRejectTheNamesWithMarkdownInThem() {
        for (var old : List.of("clean-markdown", "convert-to-markdown", "convert-from-markdown")) {
            assertThatThrownBy(() -> StepId.parse(old)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void shouldAlwaysRunTheGlossaryAndNotAllowSelectingIt() {
        assertThat(StepId.all()).doesNotContain(StepId.LOAD_GLOSSARY);
        assertThatThrownBy(() -> StepId.parse("load-glossary")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectAnUnknownStepAndListTheValidOnes() {
        assertThatThrownBy(() -> StepId.parse("correct-text,dich"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'dich'")
                .hasMessageContaining("rebuild-structure");
    }

    @Test
    void shouldRejectAnEmptyList() {
        assertThatThrownBy(() -> StepId.parse(" , ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StepId.parse(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectTheNamesUsedBeforeTheRename() {
        for (var old : List.of(
                "fix-ocr",
                "text-correct",
                "structure-source",
                "translate-segments",
                "format-translation",
                "run-auto-qa",
                "flag-source-issues",
                "polish-target",
                "export")) {
            assertThatThrownBy(() -> StepId.parse(old))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Unknown step '" + old + "'");
        }
    }

    @Test
    void shouldNumberTheOutputFilesFromTheIngestStep() {
        assertThat(StepId.INGEST_DOCUMENT.filePrefix()).isEqualTo("00_");
        assertThat(StepId.CORRECT_TEXT.outputName("md")).isEqualTo("02_correct_text.md");
        assertThat(StepId.TRANSLATE.outputName("md")).isEqualTo("06_translate.md");
        assertThat(StepId.EXPORT_DOCX.filePrefix()).isEqualTo("12_");
    }

    @Test
    void shouldKeepTheCacheNamespaceOfTheLlmStepsFromBeforeTheRename() {
        assertThat(StepId.CORRECT_TEXT.cacheNamespace()).isEqualTo("text-correct");
        assertThat(StepId.TRANSLATE.cacheNamespace()).isEqualTo("translate");
        assertThat(StepId.REFINE_TRANSLATION.cacheNamespace()).isEqualTo("polish-target");
        assertThat(StepId.FORMAT_FORMULAS.cacheNamespace()).isEqualTo("format-target");
    }

    @Test
    void shouldGroupTheStepsIntoStages() {
        assertThat(StepId.INGEST_DOCUMENT.stage()).isEqualTo(Stage.INTAKE);
        assertThat(StepId.READ_SOURCE.stage()).isEqualTo(Stage.INTAKE);
        assertThat(StepId.CORRECT_TEXT.stage()).isEqualTo(Stage.PREPROCESS);
        assertThat(StepId.TRANSLATE.stage()).isEqualTo(Stage.TRANSLATE);
        assertThat(StepId.SCAN_TRANSLATION.stage()).isEqualTo(Stage.QA);
        assertThat(StepId.VERIFY_DOSES.stage()).isEqualTo(Stage.QA);
        assertThat(StepId.EXPORT_DOCX.stage()).isEqualTo(Stage.PUBLISH);
    }
}
