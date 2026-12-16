package tungnn.tutor.java.tool.tcmbooktrans;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;

class TcmBookTransAppTest {

    @Test
    void shouldRunAllStepsByDefault() {
        var request = TcmBookTransApp.parse(new String[] {"book.md"}).request();

        assertThat(request.steps()).containsExactlyInAnyOrder(Step.all().toArray(new Step[0]));
        assertThat(request.targetLanguage()).isEqualTo(LanguageCode.VI);
    }

    @Test
    void shouldReadTheSelectedSteps() {
        var request = TcmBookTransApp.parse(
                        new String[] {"book.md", "--steps", "clean-markdown,translate-segments", "--lang", "en"})
                .request();

        assertThat(request.steps()).containsExactlyInAnyOrder(Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS);
        assertThat(request.targetLanguage()).isEqualTo(LanguageCode.EN);
    }

    @Test
    void shouldDropTheRefineStepsWithNoRefine() {
        var request =
                TcmBookTransApp.parse(new String[] {"book.md", "--no-refine"}).request();

        assertThat(request.steps())
                .containsExactlyInAnyOrder(Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS, Step.CONVERT_FROM_MARKDOWN);
    }

    @Test
    void shouldParseTheRefineTranslationStep() {
        var request = TcmBookTransApp.parse(
                        new String[] {"book.md", "--steps", "translate-segments,refine-translation"})
                .request();

        assertThat(request.steps()).containsExactlyInAnyOrder(Step.TRANSLATE_SEGMENTS, Step.REFINE_TRANSLATION);
    }

    @Test
    void shouldLeaveTheEngineToTheLlmOption() {
        assertThat(TcmBookTransApp.parse(new String[] {"book.md"}).request().translateEngine())
                .isEqualTo(TranslateEngine.LLM);
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--translate-engine", "x"}))
                .hasMessageContaining("Unknown option");
        assertThat(TcmBookTransApp.parse(new String[] {"book.md", "--llm", "translate-segments=claude-skill:opus:high"})
                        .llm())
                .containsEntry("translate-segments", "claude-skill:opus:high");
    }

    @Test
    void shouldRejectBadArguments() {
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--steps", "dich"}))
                .hasMessageContaining("Unknown step");
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--out"}))
                .hasMessageContaining("needs a value");
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--lang", "xx"}))
                .hasMessageContaining("Unsupported language");
        assertThatThrownBy(() ->
                        TcmBookTransApp.parse(new String[] {"book.md", "--steps", "rebuild-structure", "--no-refine"}))
                .hasMessageContaining("no step");
    }

    @Test
    void shouldCollectTheLlmOptions() {
        var args = TcmBookTransApp.parse(new String[] {
            "book.md",
            "--llm",
            "default=deepseek:deepseek-flash",
            "--llm",
            "translate-segments=claude:opus",
            "--llm",
            "refine-translation=ollama:qwen3:8b"
        });

        assertThat(args.llm())
                .containsEntry("default", "deepseek:deepseek-flash")
                .containsEntry("translate-segments", "claude:opus")
                .containsEntry("refine-translation", "ollama:qwen3:8b");
    }

    @Test
    void shouldRejectBadLlmOptions() {
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--llm", "foo=deepseek"}))
                .hasMessageContaining("Unknown step");
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--llm", "translate-segments"}))
                .hasMessageContaining("<step>=<spec>");
        assertThatThrownBy(() ->
                        TcmBookTransApp.parse(new String[] {"book.md", "--llm", "convert-from-markdown=deepseek"}))
                .hasMessageContaining("does not use an LLM");
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--llm", "clean-markdown=nope"}))
                .hasMessageContaining("Unknown LLM provider");
    }

    @Test
    void shouldRejectTheOldNameForTheLlmOfTheCorrectionStep() {
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"book.md", "--llm", "fix-ocr=anthropic"}))
                .hasMessageContaining("Unknown step 'fix-ocr'");
    }

    @Test
    void shouldTreatEveryLeadingArgumentAsAnInput() {
        var args = TcmBookTransApp.parse(new String[] {"a.md", "b.docx", "--steps", "translate-segments"});

        assertThat(args.sources()).containsExactly(Path.of("a.md"), Path.of("b.docx"));
        assertThat(args.request().source()).isEqualTo(Path.of("a.md"));
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"--steps", "translate-segments"}))
                .hasMessageContaining("Missing input file");
        assertThatThrownBy(() -> TcmBookTransApp.parse(new String[] {"a.md", "-lang", "EN"}))
                .hasMessageContaining("Unknown option: -lang");
    }
}
