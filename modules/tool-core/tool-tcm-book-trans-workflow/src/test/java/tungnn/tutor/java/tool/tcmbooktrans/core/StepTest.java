package tungnn.tutor.java.tool.tcmbooktrans.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class StepTest {

    @Test
    void shouldParseNamesIgnoringCaseAndSpaces() {
        assertThat(Step.parse(" CLEAN-MARKDOWN, translate-segments ,Convert-From-Markdown"))
                .containsExactlyInAnyOrder(Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS, Step.CONVERT_FROM_MARKDOWN);
    }

    @Test
    void shouldRunRefineTranslationBetweenTranslateAndFormat() {
        assertThat(Step.parse("refine-translation")).containsExactly(Step.REFINE_TRANSLATION);
        assertThat(Step.all())
                .doesNotContain(
                        Step.INGEST_DOCUMENT, Step.CONVERT_TO_MARKDOWN, Step.FLAG_SOURCE_ISSUES, Step.RUN_AUTO_QA);
        assertThat(Step.REFINE_TRANSLATION.ordinal()).isEqualTo(Step.TRANSLATE_SEGMENTS.ordinal() + 1);
        assertThat(Step.FORMAT_TRANSLATION.ordinal()).isEqualTo(Step.REFINE_TRANSLATION.ordinal() + 1);
    }

    @Test
    void shouldAlwaysRunTheGlossaryAndNotAllowSelectingIt() {
        assertThat(Step.all()).doesNotContain(Step.LOAD_GLOSSARY);
        assertThatThrownBy(() -> Step.parse("load-glossary")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectAnUnknownStepAndListTheValidOnes() {
        assertThatThrownBy(() -> Step.parse("clean-markdown,dich"))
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
        assertThat(Step.CONVERT_TO_MARKDOWN.outputName("md")).isEqualTo("01_convert_to_markdown.md");
        assertThat(Step.TRANSLATE_SEGMENTS.outputName("md")).isEqualTo("06_translate_segments.md");
        assertThat(Step.CONVERT_FROM_MARKDOWN.filePrefix()).isEqualTo("10_");
    }

    @Test
    void shouldKeepTheCacheNamespaceOfTheLlmStepsFromBeforeTheRename() {
        assertThat(Step.CLEAN_MARKDOWN.cacheNamespace()).isEqualTo("text-correct");
        assertThat(Step.TRANSLATE_SEGMENTS.cacheNamespace()).isEqualTo("translate");
        assertThat(Step.REFINE_TRANSLATION.cacheNamespace()).isEqualTo("polish-target");
        assertThat(Step.FORMAT_TRANSLATION.cacheNamespace()).isEqualTo("format-target");
    }

    @Test
    void shouldGroupTheStepsIntoStages() {
        assertThat(Step.INGEST_DOCUMENT.stage()).isEqualTo(Stage.INTAKE);
        assertThat(Step.CLEAN_MARKDOWN.stage()).isEqualTo(Stage.PREPROCESS);
        assertThat(Step.TRANSLATE_SEGMENTS.stage()).isEqualTo(Stage.TRANSLATE);
        assertThat(Step.RUN_AUTO_QA.stage()).isEqualTo(Stage.QA);
        assertThat(Step.CONVERT_FROM_MARKDOWN.stage()).isEqualTo(Stage.PUBLISH);
    }
}
