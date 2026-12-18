package tungnn.tutor.java.tool.doctrans.tcm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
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
        assertThat(TcmDocTransApp.parse(new String[] {"book.md", "--llm", "translate=claude-skill-opus-5.5@high"})
                        .llm())
                .containsEntry("translate", "claude-skill-opus-5.5@high");
    }

    @Test
    void shouldRejectBadArguments() {
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--steps", "dich"}))
                .hasMessageContaining("Unknown step");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--out"}))
                .hasMessageContaining("needs a value");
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
            "--llm",
            "default=deepseek-v4-flash",
            "--llm",
            "translate=claude-chat-opus-5.5",
            "--llm",
            "refine-translation=ollama-qwen3-4b"
        });

        assertThat(args.llm())
                .containsEntry("default", "deepseek-v4-flash")
                .containsEntry("translate", "claude-chat-opus-5.5")
                .containsEntry("refine-translation", "ollama-qwen3-4b");
    }

    @Test
    void shouldRejectBadLlmOptions() {
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--llm", "foo=deepseek"}))
                .hasMessageContaining("Unknown step");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--llm", "translate"}))
                .hasMessageContaining("<step>=<spec>");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--llm", "export-docx=deepseek"}))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--llm", "correct-text=nope"}))
                .hasMessageContaining("Unknown LLM model");
    }

    @Test
    void shouldRejectTheOldNameForTheLlmOfTheCorrectionStep() {
        assertThatThrownBy(() -> TcmDocTransApp.parse(new String[] {"book.md", "--llm", "fix-ocr=anthropic"}))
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
}
