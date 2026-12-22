package tungnn.tutor.java.tool.hub.plugin.doctranstcm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GateResult;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.TcmBatchReport;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.TcmRunReport;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.llm.LlmChoice;

class TcmDocTransToolTest {

    private final TcmDocTransTool tool = new TcmDocTransTool();

    @Test
    void shouldListEveryStepAndLockTheOnesThatAlwaysRun() {
        var steps =
                tool.params().stream().filter(p -> p.name().startsWith("step-")).toList();

        assertThat(steps).hasSize(StepId.values().length);
        assertThat(steps).extracting(p -> p.name()).contains("step-correct-text", "step-export-docx");
        assertThat(steps)
                .filteredOn(p -> p.locked())
                .extracting(p -> p.name())
                .containsExactlyInAnyOrder(
                        "step-ingest-document",
                        "step-read-source",
                        "step-scan-source",
                        "step-load-glossary",
                        "step-localize-headings",
                        "step-scan-translation",
                        "step-verify-doses");
        assertThat(steps.get(1).description()).isEqualTo("01 read-source");
    }

    @Test
    void shouldKeepTheFormFreeOfHintsButExplainTheFormatsToMcp() {
        var params = tool.params();

        assertThat(params).allMatch(p -> p.hint() == null);
        assertThat(params)
                .filteredOn(p -> p.name().startsWith("llm-") && p.name().endsWith("-provider") && p.mcpHint() != null)
                .singleElement()
                .extracting(p -> p.mcpHint())
                .asString()
                .contains("claude-session", "claude-chat");
    }

    @Test
    void shouldOfferTheEngineProvidersOnlyForTranslate() {
        var params = tool.params();
        var provider = params.stream()
                .filter(p -> p.name().equals("provider"))
                .findFirst()
                .orElseThrow();
        var translate = params.stream()
                .filter(p -> p.name().equals("llm-translate-provider"))
                .findFirst()
                .orElseThrow();
        var refine = params.stream()
                .filter(p -> p.name().equals("llm-refine-translation-provider"))
                .findFirst()
                .orElseThrow();
        var skill = params.stream()
                .filter(p -> p.name().equals("skill"))
                .findFirst()
                .orElseThrow();

        assertThat(provider.type()).startsWith("enum:").contains("claude-chat", "claude-skill", "claude-session");
        assertThat(translate.type()).contains("claude-session", "claude-skill");
        assertThat(refine.type()).contains("claude-chat").doesNotContain("claude-session", "claude-skill");
        assertThat(refine.required()).isFalse();
        assertThat(skill.visibleWhen()).isEqualTo("provider=claude-skill");
        var translateSkill = params.stream()
                .filter(p -> p.name().equals("llm-translate-skill"))
                .findFirst()
                .orElseThrow();
        assertThat(translateSkill.visibleWhen()).isEqualTo("llm-translate-provider=claude-skill");
        assertThat(List.of(skill, translateSkill)).extracting(ParamSpec::type).containsOnly("string");
    }

    @Test
    void shouldPreferTheSkillOfTheTranslateStep() {
        assertThat(TcmDocTransTool.skillOf(Map.of("skill", "shared", "llm-translate-skill", "own")))
                .isEqualTo("own");
        assertThat(TcmDocTransTool.skillOf(Map.of("skill", "shared", "llm-translate-skill", " ")))
                .isEqualTo("shared");
        assertThat(TcmDocTransTool.skillOf(Map.of())).isNull();
    }

    @Test
    void shouldExposeFileLanguageAndProviderParams() {
        assertThat(tool.params())
                .extracting(p -> p.name())
                .contains(
                        "file",
                        "targetLang",
                        "provider",
                        "model",
                        "effort",
                        "temperature",
                        "skill",
                        "step-translate",
                        "step-export-docx",
                        "step-load-glossary",
                        "llm-translate-provider",
                        "llm-translate-model",
                        "llm-format-formulas-effort",
                        "zipOutputs")
                .doesNotContain(
                        "translateEngine",
                        "claudeSkillModel",
                        "steps",
                        "llm",
                        "refineVietnamese",
                        "step-convert-to-markdown",
                        "step-clean-markdown",
                        "step-translate-segments",
                        "llm-translate-segments-provider",
                        "step-format-translation",
                        "llm-format-translation-provider",
                        "llm-export-docx-provider",
                        "llm-translate");
    }

    @Test
    void shouldRejectWhenNoStepIsSelected() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());
        var in = new HashMap<String, Object>(
                Map.of("file", md, "targetLang", "VI", "provider", "deepseek", "model", "deepseek-v4-flash"));
        tool.params().stream().filter(p -> p.name().startsWith("step-")).forEach(p -> in.put(p.name(), false));

        assertThatThrownBy(() -> tool.execute(null, in))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Select at least one step");
    }

    @Test
    void shouldRejectInvalidStepLlm() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());

        assertThatThrownBy(() -> tool.execute(
                        null,
                        Map.of(
                                "file",
                                md,
                                "targetLang",
                                "VI",
                                "provider",
                                "deepseek",
                                "model",
                                "deepseek-v4-flash",
                                "llm-translate-provider",
                                "nope")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("nope");
    }

    @Test
    void shouldRejectAnEngineSpecForAnotherStep() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());

        assertThatThrownBy(() -> tool.execute(
                        null,
                        Map.of(
                                "file",
                                md,
                                "targetLang",
                                "VI",
                                "provider",
                                "deepseek",
                                "model",
                                "deepseek-v4-flash",
                                "llm-correct-text-provider",
                                "claude-session",
                                "llm-correct-text-model",
                                "claude-opus-5.5")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("only for translate");
    }

    @Test
    void shouldGiveTheOtherStepsTheClaudeOfAnEngineModel() throws ToolException {
        var overrides = TcmDocTransTool.llmOverrides(
                null, Map.of("provider", "claude-session", "model", "claude-opus-5.5", "effort", "high"));

        assertThat(overrides.forStep(StepId.TRANSLATE))
                .isEqualTo(new LlmOptions("claude-session", "claude-opus-5.5", "high", null));
        assertThat(overrides.forStep(StepId.CORRECT_TEXT))
                .isEqualTo(new LlmOptions("claude-chat", "claude-opus-5.5", "high", null));
    }

    @Test
    void shouldKeepTheOwnFieldsOfAStepAndTheFallbackOfTheForm() throws ToolException {
        var fallback = LlmChoice.of(new LlmSettings(LlmProvider.DEEPSEEK, LlmModel.DEEPSEEK_V4_FLASH));

        var overrides = TcmDocTransTool.llmOverrides(fallback, Map.of("llm-translate-effort", "max"));

        assertThat(overrides.forStep(StepId.TRANSLATE)).isEqualTo(new LlmOptions(null, null, "max", null));
        assertThat(overrides.defaults().provider()).isEqualTo("deepseek");
        assertThat(overrides.forStep(StepId.REFINE_TRANSLATION).model()).isEqualTo("deepseek-v4-flash");
    }

    @Test
    void shouldGroupTheLlmFieldsOfEachStepUnderAdvanced() {
        var fields = tool.params().stream()
                .filter(p -> p.name().startsWith("llm-translate-"))
                .toList();

        assertThat(fields)
                .extracting(ParamSpec::name)
                .containsExactly(
                        "llm-translate-provider",
                        "llm-translate-model",
                        "llm-translate-effort",
                        "llm-translate-temperature",
                        "llm-translate-skill");
        assertThat(fields).extracting(ParamSpec::group).containsOnly(ParamSpec.advancedSubgroup("LLM translate"));
    }

    @Test
    void shouldGroupTheDefaultLlmFieldsBeforeTheSteps() {
        var params = tool.params();

        assertThat(params.stream().filter(p -> "LLM".equals(p.group())))
                .extracting(ParamSpec::name)
                .containsExactly("provider", "model", "effort", "temperature", "skill");
        assertThat(params.stream()
                        .map(ParamSpec::group)
                        .filter(Objects::nonNull)
                        .distinct())
                .startsWith("LLM", "Steps");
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

    @Test
    void shouldNameEveryUnsupportedFileOfABatch() {
        var files = List.of(
                new ToolFile("book.md", "text/markdown", "# a".getBytes()),
                new ToolFile("a.pdf", "application/pdf", new byte[] {1}),
                new ToolFile("b.xls", "application/vnd.ms-excel", new byte[] {1}));

        assertThatThrownBy(() -> tool.execute(null, Map.of("file", files, "targetLang", "VI")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("'a.pdf', 'b.xls'");
    }

    @Test
    void shouldRunEveryUploadedFileAndZipTheBatch(@TempDir Path dir) throws Exception {
        var files = List.of(
                new ToolFile("book.md", "text/markdown", "# a\n\ntext\n".getBytes()),
                new ToolFile("book.md", "text/markdown", "# b\n\ntext\n".getBytes()));
        // only the export step, so no LLM is called
        var in = new HashMap<String, Object>(
                Map.of("file", files, "targetLang", "VI", "provider", "claude-chat", "model", "claude-sonnet-5.5"));
        tool.params().stream().filter(p -> p.name().startsWith("step-")).forEach(p -> in.put(p.name(), false));
        in.put("step-export-docx", true);

        var all = tool.execute(context(dir), in);
        in.put("zipOutputs", false);
        var finalOnly = tool.execute(context(dir), in);

        assertThat(all.incomplete()).isFalse();
        assertThat(all.message()).contains("# Batch translation report", "succeeded: 2, failed: 0");
        assertThat(((ToolFile) all.data()).filename()).isEqualTo("batch-2-files-tcm-book-trans.zip");
        assertThat(entryNames(all))
                .contains("batch-report.md")
                .anyMatch(name -> name.startsWith("01-book/") && name.endsWith("report.md"))
                .anyMatch(name -> name.startsWith("02-book/") && name.endsWith("report.md"));
        assertThat(entryNames(finalOnly))
                .hasSize(5)
                .contains("batch-report.md", "01-report.md", "02-report.md")
                .anyMatch(name -> name.startsWith("01-") && name.endsWith(".docx"))
                .anyMatch(name -> name.startsWith("02-") && name.endsWith(".docx"));
    }

    @Test
    void shouldMarkTheBatchIncompleteAndKeepTheRunFolderOfAFailedFile(@TempDir Path dir) throws Exception {
        var runDir = Files.createDirectories(dir.resolve("02-bad/run"));
        Files.writeString(runDir.resolve("report.md"), "failed");
        var last = Files.writeString(dir.resolve("last.md"), "# ok");
        var batch = new TcmBatchReport(
                dir,
                List.of(
                        new TcmBatchReport.Succeeded(Path.of("good.md"), report(List.of(), last, dir.resolve("01"))),
                        new TcmBatchReport.Failed(Path.of("bad.md"), runDir, "boom", null, null),
                        new TcmBatchReport.Failed(Path.of("gone.md"), dir.resolve("none"), "io", null, null)),
                List.of(),
                null);

        var result = TcmDocTransTool.batchResult(batch, false);

        assertThat(result.incomplete()).isTrue();
        assertThat(result.message()).startsWith("WARNING: 2/3 files failed");
        assertThat(entryNames(result)).containsExactly("01-last.md", "02-failed-bad/report.md");
    }

    private static ToolContext context(Path dataDir) {
        return new ToolContext() {
            @Override
            public Logger logger() {
                return LoggerFactory.getLogger(TcmDocTransToolTest.class);
            }

            @Override
            public Path dataDir() {
                return dataDir;
            }
        };
    }

    private static List<String> entryNames(ToolResult result) throws IOException {
        var names = new ArrayList<String>();
        var content = ((ToolFile) result.data()).content();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                names.add(e.getName());
            }
        }
        return names;
    }

    private static TcmRunReport report(List<GateResult> gates) {
        return report(gates, Path.of("last.md"), Path.of("run"));
    }

    private static TcmRunReport report(List<GateResult> gates, Path finalFile, Path runDir) {
        return new TcmRunReport(
                "book",
                LanguageCode.VI,
                null,
                finalFile,
                runDir,
                Set.of(StepId.EXPORT_DOCX),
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
        var warn = new GateResult("format-target", List.of("1 section differs"), List.of(), false);

        var message = TcmDocTransTool.resultMessage(report(List.of(warn)));

        assertThat(message).startsWith("WARNING: WARN format-target").contains("# Translation report: book");
    }

    @Test
    void shouldLeaveTheMessageUntouchedWithoutWarnings() {
        var pass = new GateResult("format-target", List.of(), List.of(), false);
        var report = report(List.of(pass));

        assertThat(TcmDocTransTool.resultMessage(report)).isEqualTo(report.render());
    }

    @Test
    void shouldFallBackToTheSingleFileWhenZippingFails(@TempDir Path dir) throws Exception {
        var last = dir.resolve("05_translate.md");
        Files.writeString(last, "# xin chao");
        var report = report(List.of(), last, dir.resolve("missing-run-dir"));

        var result = TcmDocTransTool.successResult(report, "done", true);

        assertThat(result.success()).isTrue();
        assertThat(result.message()).startsWith("done").contains("NOTE: packaging as a zip failed");
        assertThat(((ToolFile) result.data()).filename()).isEqualTo("05_translate.md");
    }

    @Test
    void shouldPreferTheProviderOfTheFormOverTheStepVariables() throws ToolException {
        Map<String, String> env = Map.of(
                "TCM_LLM_REFINE_TRANSLATION_PROVIDER", "deepseek",
                "TCM_LLM_REFINE_TRANSLATION_MODEL", "deepseek-v4-flash",
                "TCM_LLM_CORRECT_TEXT_PROVIDER", "deepseek",
                "TCM_LLM_CORRECT_TEXT_MODEL", "deepseek-v4-flash");

        var specs = ChatSpecUtils.resolve(
                TcmDocTransTool.llmOverrides(
                        null,
                        Map.of(
                                "provider", "google-genai",
                                "model", "gemini-3.6-flash",
                                "llm-translate-provider", "anthropic",
                                "llm-translate-model", "claude-sonnet-5.5")),
                env::get);

        assertThat(specs.get(StepId.TRANSLATE)).hasToString("anthropic:claude-sonnet-5-5");
        assertThat(specs.get(StepId.CORRECT_TEXT)).hasToString("google-genai:gemini-3.6-flash");
        assertThat(specs.get(StepId.REFINE_TRANSLATION)).hasToString("google-genai:gemini-3.6-flash");
        assertThat(specs.get(StepId.FORMAT_FORMULAS)).hasToString("google-genai:gemini-3.6-flash");
    }
}
