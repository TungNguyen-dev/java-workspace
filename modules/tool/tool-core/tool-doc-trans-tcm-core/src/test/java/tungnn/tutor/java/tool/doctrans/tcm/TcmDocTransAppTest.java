package tungnn.tutor.java.tool.doctrans.tcm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.TranslationEngine;

class TcmDocTransAppTest {

    @Test
    void shouldRunAllStepsByDefault() {
        var request = TcmDocTransApp.parse(new String[] {"book.md"}).request();

        assertThat(request.steps()).containsExactlyInAnyOrder(StepId.all().toArray(new StepId[0]));
        assertThat(request.targetLanguage()).isEqualTo(LanguageCode.VI);
    }

    @Test
    void shouldReadTheSelectedSteps() {
        var request = TcmDocTransApp.parse(
                        new String[] {"book.md", "--steps", "correct-text,translate", "--lang", "en"})
                .request();

        assertThat(request.steps()).containsExactlyInAnyOrder(StepId.CORRECT_TEXT, StepId.TRANSLATE);
        assertThat(request.targetLanguage()).isEqualTo(LanguageCode.EN);
    }

    @Test
    void shouldDropTheRefineStepsWithNoRefine() {
        var request =
                TcmDocTransApp.parse(new String[] {"book.md", "--no-refine"}).request();

        assertThat(request.steps())
                .containsExactlyInAnyOrder(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.EXPORT_DOCX);
    }

    @Test
    void shouldParseTheRefineTranslationStep() {
        var request = TcmDocTransApp.parse(new String[] {"book.md", "--steps", "translate,refine-translation"})
                .request();

        assertThat(request.steps()).containsExactlyInAnyOrder(StepId.TRANSLATE, StepId.REFINE_TRANSLATION);
    }

    @Test
    void shouldLeaveTheEngineToTheLlmOption() {
        assertThat(TcmDocTransApp.parse(new String[] {"book.md"}).request().translateEngine())
                .isEqualTo(TranslationEngine.LLM);
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--translate-engine", "x"}))
                .hasMessageContaining("Unknown option");
        var args = TcmDocTransApp.parse(new String[] {
            "book.md", "--translate-provider", "claude-cli", "--translate-model", "claude-opus-5.6", "--skill", "x"
        });
        assertThat(args.llm().forStep(StepId.TRANSLATE).provider()).isEqualTo("claude-cli");
        assertThat(args.skill()).isEqualTo("x");
        assertThat(args.claudeSession()).isFalse();
        assertThat(TcmDocTransApp.parse(new String[] {"book.md", "--claude-session", "--lang", "VI"})
                        .claudeSession())
                .isTrue();
    }

    @Test
    void shouldRejectBadArguments() {
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--steps", "dich"}))
                .hasMessageContaining("Unknown step");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--out"}))
                .hasMessageContaining("Missing value for --out");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--lang", "xx"}))
                .hasMessageContaining("Unsupported language");
        assertThatThrownBy(() ->
                        TcmDocTransApp.parse(new String[] {"book.md", "--steps", "rebuild-structure", "--no-refine"}))
                .hasMessageContaining("no step");
    }

    @Test
    void shouldCollectTheLlmOptions() {
        var args = TcmDocTransApp.parse(new String[] {
            "book.md",
            "--provider",
            "deepseek",
            "--model",
            "deepseek-v4-flash",
            "--effort",
            "high",
            "--translate-provider",
            "claude-cli",
            "--translate-model",
            "claude-opus-5.6",
            "--refine-translation-temperature",
            "0.4"
        });

        assertThat(args.llm().defaults()).isEqualTo(new LlmOptions("deepseek", "deepseek-v4-flash", "high", null));
        assertThat(args.llm().forStep(StepId.TRANSLATE))
                .isEqualTo(new LlmOptions("claude-cli", "claude-opus-5.6", null, null));
        assertThat(args.llm().forStep(StepId.REFINE_TRANSLATION)).isEqualTo(new LlmOptions(null, null, null, "0.4"));
    }

    @Test
    void shouldRejectBadLlmOptions() {
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--foo-provider", "deepseek"}))
                .hasMessageContaining("Unknown step");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--translate-model"}))
                .hasMessageContaining("Missing value for --translate-model");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--export-docx-provider", "deepseek"}))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--llm", "translate=deepseek"}))
                .hasMessageContaining("Unknown option: --llm");
    }

    @Test
    void shouldRejectTheOldNameForTheLlmOfTheCorrectionStep() {
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--fix-ocr-provider", "anthropic"}))
                .hasMessageContaining("Unknown step 'fix-ocr'");
    }

    @Test
    void shouldTreatEveryLeadingArgumentAsAnInput() {
        var args = TcmDocTransApp.parse(new String[] {"a.md", "b.docx", "--steps", "translate"});

        assertThat(args.sources()).containsExactly(Path.of("a.md"), Path.of("b.docx"));
        assertThat(args.request().source()).isEqualTo(Path.of("a.md"));
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"--steps", "translate"}))
                .hasMessageContaining("Missing input file");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"a.md", "-lang", "EN"}))
                .hasMessageContaining("Unknown option: -lang");
    }

    @Test
    void shouldTakeTheGlossaryDirectoryFromTheOptionBeforeTheEnvironment() {
        var fromEnv = TcmDocTransApp.parse(new String[] {"book.md"}, key -> "terms-env")
                .request();
        var fromOption = TcmDocTransApp.parse(
                        new String[] {"book.md", "--glossary-dir", "terms-option"}, key -> "terms-env")
                .request();

        assertThat(fromEnv.glossarySource().describe()).isEqualTo("directory terms-env");
        assertThat(fromOption.glossarySource().describe()).isEqualTo("directory terms-option");
    }
}
