package tungnn.tutor.java.tool.hub.plugin.meddoc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.quality.GateResult;
import tungnn.tutor.java.tool.meddoc.llm.ChatSpecUtils;
import tungnn.tutor.java.tool.meddoc.service.report.MedDocReport;

class MedDocTranslateToolTest {

    private final MedDocTranslateTool tool = new MedDocTranslateTool();

    @Test
    void shouldExposeFileLanguageAndProviderParams() {
        assertThat(tool.params())
                .extracting(p -> p.name())
                .contains(
                        "file",
                        "targetLang",
                        "provider",
                        "step-translate",
                        "step-export",
                        "llm-translate",
                        "llm-format-target",
                        "zipOutputs")
                .doesNotContain(
                        "model", "steps", "llm", "refineVietnamese", "step-load", "step-glossary", "llm-export");
    }

    @Test
    void shouldRejectWhenNoStepIsSelected() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());
        var in = new HashMap<String, Object>(Map.of("file", md, "targetLang", "VI"));
        tool.params().stream().filter(p -> p.name().startsWith("step-")).forEach(p -> in.put(p.name(), false));

        assertThatThrownBy(() -> tool.execute(null, in))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Select at least one step");
    }

    @Test
    void shouldRejectInvalidStepLlm() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());

        assertThatThrownBy(() -> tool.execute(null, Map.of("file", md, "targetLang", "VI", "llm-translate", "nope:x")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("translate");
    }

    @Test
    void shouldRejectMissingFile() {
        assertThatThrownBy(() -> tool.execute(null, Map.of())).isInstanceOf(ToolException.class);
    }

    @Test
    void shouldRejectUnsupportedExtension() {
        var pdf = new ToolFile("book.pdf", "application/pdf", new byte[] {1});

        assertThatThrownBy(() -> tool.execute(null, Map.of("file", pdf, "targetLang", "VI")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Unsupported file");
    }

    private static MedDocReport report(List<GateResult> gates) {
        return report(gates, Path.of("last.md"), Path.of("run"));
    }

    private static MedDocReport report(List<GateResult> gates, Path finalFile, Path runDir) {
        return new MedDocReport(
                "book",
                LanguageCode.VI,
                null,
                finalFile,
                runDir,
                Set.of(Step.CHECK_DOSES),
                null,
                List.of(),
                0,
                0,
                null,
                List.of(),
                List.of(),
                List.of(),
                gates,
                List.of(),
                List.of(),
                null);
    }

    @Test
    void shouldPrefixTheMessageWithWarningsWhenAGateWarned() {
        var warn = new GateResult("check-doses", List.of("1 section differs"), List.of(), false);

        var message = MedDocTranslateTool.resultMessage(report(List.of(warn)));

        assertThat(message).startsWith("WARNING: WARN check-doses").contains("# Translation report: book");
    }

    @Test
    void shouldLeaveTheMessageUntouchedWithoutWarnings() {
        var pass = new GateResult("check-doses", List.of(), List.of(), false);
        var report = report(List.of(pass));

        assertThat(MedDocTranslateTool.resultMessage(report)).isEqualTo(report.render());
    }

    @Test
    void shouldFallBackToTheSingleFileWhenZippingFails(@TempDir Path dir) throws Exception {
        var last = dir.resolve("06_translate.md");
        Files.writeString(last, "# xin chao");
        var report = report(List.of(), last, dir.resolve("missing-run-dir"));

        var result = MedDocTranslateTool.successResult(report, "done", true);

        assertThat(result.success()).isTrue();
        assertThat(result.message()).startsWith("done").contains("NOTE: packaging as a zip failed");
        assertThat(((ToolFile) result.data()).filename()).isEqualTo("06_translate.md");
    }

    @Test
    void shouldPreferTheProviderOfTheFormOverTheStepVariables() throws ToolException {
        Map<String, String> env = Map.of(
                "DOCTRANS_LLM_DEFAULT", "deepseek",
                "DOCTRANS_LLM_POLISH_TARGET", "gemini",
                "DOCTRANS_LLM_FIX_OCR", "deepseek");

        var specs = ChatSpecUtils.resolve(
                MedDocTranslateTool.llmOverrides("openai", Map.of("llm-translate", "anthropic")), env::get);

        assertThat(specs.get(Step.TRANSLATE)).hasToString("anthropic");
        assertThat(specs.get(Step.TEXT_CORRECT)).hasToString("openai");
        assertThat(specs.get(Step.POLISH_TARGET)).hasToString("openai");
        assertThat(specs.get(Step.FORMAT_TARGET)).hasToString("openai");
    }
}
