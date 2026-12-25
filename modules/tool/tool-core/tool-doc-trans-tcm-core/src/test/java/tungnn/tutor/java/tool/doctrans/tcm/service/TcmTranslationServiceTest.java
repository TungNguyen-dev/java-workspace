package tungnn.tutor.java.tool.doctrans.tcm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.advisor.cache.CacheMode;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.model.ClaudeCliSessionChatModel;
import tungnn.tutor.java.ai.skill.LlmSkillFailure;
import tungnn.tutor.java.ai.skill.LlmSkillResult;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.TranslationEngine;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.FileGlossarySource;
import tungnn.tutor.java.tool.doctrans.tcm.core.glossary.GlossarySourceUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateException;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.TcmRunReport;

class TcmTranslationServiceTest {

    @TempDir
    Path dir;

    private static TextChat llm(UnaryOperator<String> ocr, UnaryOperator<String> translate) {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            String system = i.getArgument(0);
            String user = i.getArgument(1);
            if (system.contains("dịch giả")) {
                return translate.apply(user);
            }
            return system.contains("hiệu đính") ? ocr.apply(user) : user;
        });
        return llm;
    }

    private static StepChats chats(TextChat chat) {
        return StepChats.of(step -> ConfiguredChat.of(chat));
    }

    private static TcmTranslationService service(TextChat chat) {
        return new TcmTranslationService(chats(chat));
    }

    private static TcmTranslationService labelledLenient(TextChat llm) {
        return labelledLenient(llm, "fake-model");
    }

    private static TcmTranslationService labelledLenient(TextChat llm, String label) {
        return lenient(StepChats.of(step -> new ConfiguredChat(llm, null, false, label)));
    }

    private static TcmTranslationService lenient(TextChat llm) {
        return lenient(chats(llm));
    }

    private static TcmTranslationService lenient(StepChats stepChats) {
        var defaults = GatePolicy.defaults();
        return new TcmTranslationService(
                stepChats,
                new GatePolicy(
                        defaults.minSourceHan(),
                        defaults.minTextCorrectHanRetention(),
                        defaults.minStructureSourceHanRetention(),
                        Integer.MAX_VALUE,
                        defaults.minBlockRatio(),
                        defaults.maxBlockRatio(),
                        1.0,
                        defaults.maxFormatTargetLlmFailures()));
    }

    private TcmTranslationRequest request(Path source, LanguageCode target, EnumSet<StepId> steps) {
        return new TcmTranslationRequest(source, target, dir.resolve("out"), steps);
    }

    private static TextChat counting(TextChat delegate, AtomicInteger calls) {
        return (system, user) -> {
            calls.incrementAndGet();
            return delegate.chat(system, user);
        };
    }

    private TcmTranslationRequest cachedRequest(Path source, CacheMode mode) {
        return request(source, LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.EXPORT_DOCX))
                .withCache(mode, dir.resolve("cache"));
    }

    private Path cacheSample() throws IOException {
        var source = dir.resolve("cache.md");
        Files.writeString(source, "# 请热剂\n\n本方用于气分热盛证。\n");
        return source;
    }

    private static TextChat sampleLlm() {
        return llm(text -> text.replace("请", "清"), text -> text.replace("清热剂", "Bài thuốc thanh nhiệt"));
    }

    @Test
    void shouldTranslateWithTheClaudeSkillWithoutCorrectingOrPolishing() throws IOException {
        var source = cacheSample();
        var calls = new AtomicInteger();
        var translator = new ClaudeSkillTranslator(
                (skillName, prompt, system, workDir) -> {
                    calls.incrementAndGet();
                    try {
                        Files.writeString(
                                workDir.resolve("translated.md"),
                                "# Bài thuốc thanh nhiệt\n\nDùng cho chứng nhiệt thịnh.\n");
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return new LlmSkillResult("short report", 0.25, 10, 20, 0);
                },
                "my-skill",
                null,
                "model");
        var chats = StepChats.of(step -> {
            throw new AssertionError("No LLM chat is expected for " + step);
        });
        var service = new TcmTranslationService(chats, () -> translator);
        var request = request(
                        source,
                        LanguageCode.VI,
                        EnumSet.of(
                                StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.REFINE_TRANSLATION, StepId.EXPORT_DOCX))
                .withCache(CacheMode.ON, dir.resolve("cache"))
                .withTranslationEngine(TranslationEngine.CLAUDE_SKILL);
        request = new TcmTranslationRequest(
                request.source(),
                request.targetLanguage(),
                request.outputDir(),
                request.steps(),
                new FileGlossarySource(
                        Files.writeString(dir.resolve("glossary.csv"), "source,target\n清热,thanh nhiệt\n")),
                request.cacheMode(),
                request.cacheDir(),
                request.translateEngine());

        var first = service.run(request);
        var second = service.run(request);

        assertThat(calls).hasValue(1);
        assertThat(first.steps()).containsExactlyInAnyOrder(StepId.TRANSLATE, StepId.EXPORT_DOCX);
        assertThat(first.render())
                .contains(
                        "### 3. correct-text (preprocess) — skipped",
                        "correct-text: " + TcmRunReport.CLAUDE_SKILL_SKIP,
                        "refine-translation: " + TcmRunReport.CLAUDE_SKILL_SKIP,
                        "- Translated by: Claude CLI skill",
                        "translate (Claude skill): cost $0.2500");
        assertThat(first.runDir().resolve("claude_skill_report.md")).content().isEqualTo("short report");
        assertThat(first.runDir().resolve("06_translate.md")).content().contains("Bài thuốc thanh nhiệt");
        assertThat(first.runDir().resolve("01_read_source.md")).exists();
        assertThat(first.runDir().resolve("02_correct_text.md")).doesNotExist();
        assertThat(first.runDir().resolve("05_load_glossary.md")).exists();
        assertThat(second.render())
                .contains("- Cache: step output reused")
                .doesNotContain("translate (Claude skill)", "claude_skill_report.md");
    }

    @Test
    void shouldReuseCachedStepsOnTheSecondRun() throws IOException {
        var source = cacheSample();
        var calls = new AtomicInteger();
        var chat = counting(sampleLlm(), calls);

        var first = labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));
        var firstCalls = calls.get();
        var second = labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));

        assertThat(firstCalls).isPositive();
        assertThat(calls).hasValue(firstCalls);
        assertThat(second.textFixes()).isEqualTo(first.textFixes());
        assertThat(second.translatedSections()).isEqualTo(first.translatedSections());
        assertThat(second.gates()).isEqualTo(first.gates());
        assertThat(second.render()).contains("- Cache: step output reused").doesNotContain("total: ");
        assertThat(second.runDir().resolve("06_translate.md"))
                .content()
                .isEqualTo(Files.readString(first.runDir().resolve("06_translate.md")));
    }

    @Test
    void shouldFailTheReadSourceGateWhenThereIsNoChineseText() throws IOException {
        var source = dir.resolve("english.md");
        Files.writeString(source, "# Chapter\n\nplain text\n");

        assertThatThrownBy(
                        () -> lenient(sampleLlm()).run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE))))
                .isInstanceOf(QualityGateException.class)
                .hasMessageContaining("'read-source'");
    }

    @Test
    void shouldReplayTheCorrectTextStepFromTheStepCache() throws IOException {
        var source = cacheSample();
        var chat = counting(sampleLlm(), new AtomicInteger());
        labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));

        var second = labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));

        var render = second.render();
        var section = render.substring(render.indexOf("### 3. correct-text"), render.indexOf("### 4. scan-source"));
        assertThat(section).contains("- Cache: step output reused");
        assertThat(second.textFixes()).hasSize(1);
    }

    @Test
    void shouldLeaveTheSourceUncorrectedWhenCorrectTextIsNotSelected() throws IOException {
        var source = cacheSample();
        var calls = new AtomicInteger();
        var chat = counting(sampleLlm(), calls);

        var report = labelledLenient(chat)
                .run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.EXPORT_DOCX)));

        assertThat(report.textFixes()).isEmpty();
        assertThat(report.runDir().resolve("01_read_source.md")).content().contains("请热剂");
        assertThat(report.runDir().resolve("02_correct_text.md")).doesNotExist();
        assertThat(report.render()).contains("### 3. correct-text (preprocess) — not selected");
    }

    @Test
    void shouldReuseLlmAnswersWhenOnlyTheStepCacheIsGone() throws IOException {
        var source = cacheSample();
        var calls = new AtomicInteger();
        var chat = counting(sampleLlm(), calls);
        labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));
        var firstCalls = calls.get();
        try (var files = Files.walk(dir.resolve("cache").resolve("steps"))) {
            files.filter(Files::isRegularFile).forEach(f -> f.toFile().delete());
        }

        var report = labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));

        assertThat(calls).hasValue(firstCalls);
        assertThat(report.render()).contains("from the cache, 0 new");
    }

    @Test
    void shouldCallTheLlmAgainOnRefreshOrForAnotherModel() throws IOException {
        var source = cacheSample();
        var calls = new AtomicInteger();
        var chat = counting(sampleLlm(), calls);
        labelledLenient(chat).run(cachedRequest(source, CacheMode.ON));
        var firstCalls = calls.get();

        labelledLenient(chat).run(cachedRequest(source, CacheMode.REFRESH));
        assertThat(calls).hasValue(2 * firstCalls);

        labelledLenient(chat, "other-model").run(cachedRequest(source, CacheMode.ON));
        assertThat(calls).hasValue(3 * firstCalls);
    }

    @Test
    void shouldContinueTheBatchAfterAFailedFile() throws IOException {
        var good = Files.createDirectories(dir.resolve("a")).resolve("book.md");
        var bad = Files.createDirectories(dir.resolve("b")).resolve("book.md");
        Files.writeString(good, "# 请热剂\n\n本方用于气分热盛证。\n");
        Files.writeString(bad, "# 坏文件\n\n坏内容用于测试。\n");
        var chat = llm(UnaryOperator.identity(), text -> {
            if (text.contains("坏")) {
                return text;
            }
            return text.replace("请热剂", "Bài thuốc thanh nhiệt").replace("本方用于气分热盛证。", "Dùng cho chứng nhiệt.");
        });
        var template = request(bad, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.EXPORT_DOCX));

        var batch = service(chat).runAll(List.of(bad, good), template);

        assertThat(batch.items()).hasSize(2);
        assertThat(batch.failures())
                .singleElement()
                .satisfies(f -> assertThat(f.source()).isEqualTo(bad));
        assertThat(batch.succeeded()).singleElement().satisfies(s -> {
            assertThat(s.source()).isEqualTo(good);
            assertThat(s.report().outputDocx()).exists();
        });
        assertThat(batch.batchDir().getFileName().toString()).startsWith("batch_");
        assertThat(batch.items().get(0).runDir().getParent()).hasFileName("01-book");
        assertThat(batch.items().get(1).runDir().getParent()).hasFileName("02-book");
        assertThat(batch.batchDir().resolve("batch-report.md")).content().contains("succeeded: 1, failed: 1", "FAILED");
    }

    @Test
    void shouldReportOnlyItsOwnLlmCallsForEachBatchFile() throws IOException {
        var source = cacheSample();
        var template = request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.EXPORT_DOCX))
                .withCache(CacheMode.OFF, dir.resolve("cache"));

        var batch = lenient(sampleLlm()).runAll(List.of(source, source), template);

        assertThat(batch.succeeded()).hasSize(2);
        assertThat(batch.render()).contains("All files: total");
        assertThat(batch.succeeded().get(1).report().llmTotal())
                .isNotNull()
                .startsWith(batch.succeeded().get(0).report().llmTotal().split(",")[0]);
    }

    @Test
    void shouldContinueTheBatchAfterAStackOverflow() throws IOException {
        var source = cacheSample();
        var created = new AtomicInteger();
        var service = lenient(StepChats.of(step -> {
            if (created.getAndIncrement() == 0) {
                throw new StackOverflowError("too deep");
            }
            return ConfiguredChat.of(sampleLlm());
        }));

        var batch = service.runAll(
                List.of(source, source),
                request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.EXPORT_DOCX)));

        assertThat(batch.failures())
                .singleElement()
                .satisfies(f -> assertThat(f.error()).contains("too deep"));
        assertThat(batch.succeeded()).hasSize(1);
        assertThat(batch.render()).contains("#2 cache.md: ", "All files: ");
    }

    @Test
    void shouldWriteTheBatchReportWhenTheBatchStopsEarly() throws IOException {
        var source = cacheSample();
        var created = new AtomicInteger();
        var service = lenient(StepChats.of(step -> {
            if (created.getAndIncrement() == 1) {
                throw new OutOfMemoryError("simulated");
            }
            return ConfiguredChat.of(sampleLlm());
        }));
        var template = request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.EXPORT_DOCX))
                .withCache(CacheMode.OFF, dir.resolve("cache"));

        assertThatThrownBy(() -> service.runAll(List.of(source, source, source), template))
                .isInstanceOf(OutOfMemoryError.class);

        try (var files = Files.walk(dir.resolve("out"))) {
            assertThat(files.filter(f -> f.endsWith("batch-report.md")))
                    .singleElement()
                    .satisfies(report -> assertThat(report)
                            .content()
                            .contains("Files: 3, succeeded: 1, failed: 0", "Not run (the batch stopped early)"));
        }
    }

    @Test
    void shouldLeaveNoBatchFolderForARequestThatCannotRun() throws IOException {
        var source = cacheSample();
        var service = new TcmTranslationService(recording(new ArrayList<>(), true));
        var template = request(source, LanguageCode.VI, EnumSet.of(StepId.REFINE_TRANSLATION));

        assertThatThrownBy(() -> service.runAll(List.of(source, source), template))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(dir.resolve("out")).doesNotExist();
    }

    @Test
    void shouldRejectABatchBeforeAnyLlmCallWhenAnInputIsMissing() throws IOException {
        var source = cacheSample();
        var calls = new AtomicInteger();
        var service = service(counting(sampleLlm(), calls));
        var template = request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE));

        assertThatThrownBy(() -> service.runAll(List.of(source, dir.resolve("none.md")), template))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("none.md");
        assertThatThrownBy(() -> service.runAll(List.of(), template)).isInstanceOf(IllegalArgumentException.class);
        assertThat(calls).hasValue(0);
    }

    @Test
    void shouldWriteNothingToTheCacheWhenOff() throws IOException {
        labelledLenient(sampleLlm()).run(cachedRequest(cacheSample(), CacheMode.OFF));

        assertThat(dir.resolve("cache")).doesNotExist();
    }

    @Test
    void shouldWriteOneNumberedFilePerSelectedStep() throws IOException {
        var source = dir.resolve("chuong1.md");
        Files.writeString(source, "# 请热剂\n\n本方用于气分热盛证。\n");
        var service =
                lenient(llm(text -> text.replace("请", "清"), text -> text.replace("清热剂", "Bài thuốc thanh nhiệt")));

        var report = service.run(request(
                source, LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.EXPORT_DOCX)));

        var runDir = singleRunDir();
        assertThat(runDir.getFileName().toString()).matches("\\d{8}_\\d{6}(_\\d+)?");
        assertThat(report.runDir()).isEqualTo(runDir);
        assertThat(report.outputDocx())
                .hasFileName("12_chuong1_tieng_Viet.docx")
                .exists();
        assertThat(fileNames(runDir))
                .containsExactlyInAnyOrder(
                        "00_source.md",
                        "01_read_source.md",
                        "02_correct_text.md",
                        "03_scan_source.md",
                        "05_load_glossary.md",
                        "06_translate.md",
                        "10_scan_translation.md",
                        "11_verify_doses.md",
                        "12_chuong1_tieng_Viet.docx",
                        "report.md");
        assertThat(runDir.resolve("02_correct_text.md")).content().contains("清热剂");
        assertThat(runDir.resolve("06_translate.md")).content().contains("Bài thuốc thanh nhiệt");
        assertThat(report.textFixes()).hasSize(1);
        assertThat(report.translatedSections()).isEqualTo(1);
        assertThat(report.failedSections()).isZero();
        assertThat(report.render())
                .contains("Target language: Vietnamese")
                .contains("Steps: correct-text, translate, export-docx")
                .contains("Run folder: " + runDir)
                .contains("## Steps")
                .contains("### 1. ingest-document (intake) — done")
                .contains("### 3. correct-text (preprocess) — done")
                .contains("### 5. rebuild-structure (preprocess) — not selected")
                .contains("### 7. translate (translate) — done")
                .contains("### 13. export-docx (publish) — done")
                .contains("- LLM: not used")
                .contains("## LLM usage")
                .contains("correct-text: 2 calls, 0 failed, $n/a, tokens not reported by provider")
                .contains("total: 3 calls");
    }

    @Test
    void shouldStructureTranslateAndRelabelWithAllSteps() throws IOException {
        var source = dir.resolve("chuong2.md");
        Files.writeString(source, "第三章\n\n和解剂\n\n小柴胡汤\n\n【组成】柴胡半斤\n");
        var service = service(llm(
                text -> text,
                text -> text.replace("第三章 和解剂", "Chương 3 Bài thuốc hòa giải")
                        .replace("小柴胡汤", "Tiểu sài hồ thang")
                        .replace("组成", "Thành phần bài thuốc")
                        .replace("柴胡半斤", "Sài hồ nửa cân")));

        service.run(request(source, LanguageCode.VI, EnumSet.copyOf(StepId.all())));

        var runDir = singleRunDir();
        assertThat(runDir.resolve("04_rebuild_structure.md"))
                .content()
                .contains("# 第三章 和解剂")
                .contains("### 小柴胡汤")
                .contains("#### 组成");
        assertThat(runDir.resolve("06_translate.md"))
                .content()
                .contains("Thành phần bài thuốc")
                .doesNotContain("## Đại cương");
        assertThat(runDir.resolve("07_localize_headings.md"))
                .content()
                .contains("## Đại cương")
                .contains("### TIỂU SÀI HỒ THANG")
                .contains("#### Thành phần\n")
                .doesNotContain("Thành phần bài thuốc");
        assertThat(runDir.resolve("08_refine_translation.md"))
                .content()
                .contains("## Đại cương")
                .contains("#### Thành phần\n");
        assertThat(runDir.resolve("09_format_formulas.md")).content().contains("#### Thành phần\n");
    }

    @Test
    void shouldEditTheTranslationWithTheEditPrompt() throws IOException {
        var source = dir.resolve("chuong12.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            String system = i.getArgument(0);
            String user = i.getArgument(1);
            if (system.contains("biên tập viên")) {
                return user.replace("Bài thuốc thanh nhiệt", "Bài thuốc thanh nhiệt (đã biên tập)");
            }
            return user.replace("清热剂", "Bài thuốc thanh nhiệt");
        });
        var service = lenient(llm);

        var report =
                service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION)));

        var runDir = singleRunDir();
        assertThat(fileNames(runDir))
                .containsExactlyInAnyOrder(
                        "00_source.md",
                        "01_read_source.md",
                        "03_scan_source.md",
                        "05_load_glossary.md",
                        "06_translate.md",
                        "08_refine_translation.md",
                        "10_scan_translation.md",
                        "11_verify_doses.md",
                        "report.md");
        assertThat(runDir.resolve("08_refine_translation.md"))
                .content()
                .contains("Bài thuốc thanh nhiệt (đã biên tập)");
        assertThat(report.finalFile()).hasFileName("10_scan_translation.md");
        assertThat(runDir.resolve("10_scan_translation.md"))
                .hasSameTextualContentAs(runDir.resolve("08_refine_translation.md"));
        assertThat(runDir.resolve("03_scan_source.md")).hasSameTextualContentAs(runDir.resolve("01_read_source.md"));
        assertThat(report.render()).contains("PASS refine-translation");
    }

    @Test
    void shouldSkipTheEditStepForOtherTargetLanguages() throws IOException {
        var source = dir.resolve("chuong13.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var service = lenient(llm(text -> text, text -> text.replace("清热剂", "Heat-clearing")));

        var report =
                service.run(request(source, LanguageCode.EN, EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION)));

        assertThat(fileNames(singleRunDir()))
                .containsExactlyInAnyOrder(
                        "00_source.md",
                        "01_read_source.md",
                        "03_scan_source.md",
                        "06_translate.md",
                        "10_scan_translation.md",
                        "11_verify_doses.md",
                        "report.md");
        assertThat(report.skippedRefineSteps()).anyMatch(s -> s.startsWith("refine-translation: only available"));
        assertThat(report.render())
                .contains("### 9. refine-translation (translate) — skipped")
                .contains("Only available for the target language VI");
    }

    @Test
    void shouldKeepThePreviousResultAndStillExportWhenThePolishTargetFailsTheGate() throws IOException {
        var source = dir.resolve("chuong14.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            String system = i.getArgument(0);
            String user = i.getArgument(1);
            if (system.contains("biên tập viên")) {
                return user + "\n\n## Thêm tiêu đề";
            }
            return user.replace("清热剂", "Bài thuốc thanh nhiệt")
                    .replace("本方用于气分热盛证。", "Dùng cho chứng khí phận nhiệt thịnh.");
        });
        var service = service(llm);

        var report = service.run(request(
                source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION, StepId.EXPORT_DOCX)));

        assertThat(report.outputDocx()).isNotNull().exists();
        assertThat(report.finalFile().getFileName().toString()).isEqualTo("10_scan_translation.md");
        assertThat(report.warnings())
                .singleElement()
                .satisfies(gate -> assertThat(gate.stage()).isEqualTo("refine-translation"));
        assertThat(report.skippedRefineSteps())
                .anyMatch(text -> text.startsWith("refine-translation: output discarded"));
        assertThat(report.render()).contains("refine-translation (translate) — done with warnings");
    }

    @Test
    void shouldWriteAReportWhenTheSetupFailsBeforeAnyStepRuns() throws IOException {
        var source = dir.resolve("chuong9.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var service = new TcmTranslationService(StepChats.of(step -> {
            throw new IllegalStateException("bad llm config");
        }));

        assertThatThrownBy(() -> service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE))))
                .isInstanceOfSatisfying(TcmRunException.class, e -> {
                    assertThat(e.getMessage()).contains("bad llm config");
                    assertThat(e.report()).contains("Error: bad llm config");
                });

        assertThat(singleRunDir().resolve("report.md")).content().contains("Error: bad llm config");
    }

    @Test
    void shouldRunOnlyTheSelectedStepsOnAnExistingMarkdown() throws IOException {
        var source = dir.resolve("chuong3.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var service = lenient(llm(text -> text, text -> text.replace("清热剂", "Bài thuốc thanh nhiệt")));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        var runDir = singleRunDir();
        assertThat(fileNames(runDir))
                .containsExactlyInAnyOrder(
                        "00_source.md",
                        "01_read_source.md",
                        "03_scan_source.md",
                        "05_load_glossary.md",
                        "06_translate.md",
                        "10_scan_translation.md",
                        "11_verify_doses.md",
                        "report.md");
        assertThat(report.outputDocx()).isNull();
        assertThat(report.finalFile()).hasFileName("10_scan_translation.md");
        assertThat(report.render()).contains("none (export not selected)").contains("Text corrections: step not run");
    }

    @Test
    void shouldExportTheLastWrittenMarkdown() throws IOException {
        var source = dir.resolve("chuong4.md");
        Files.writeString(source, "# 请热剂\n\n本方用于气分热盛证。\n");
        var service = service(llm(text -> text.replace("请", "清"), text -> text));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT, StepId.EXPORT_DOCX)));

        assertThat(fileNames(singleRunDir()))
                .containsExactlyInAnyOrder(
                        "00_source.md",
                        "01_read_source.md",
                        "02_correct_text.md",
                        "03_scan_source.md",
                        "12_chuong4_tieng_Viet.docx",
                        "report.md");
        assertThat(report.outputDocx()).exists();
    }

    @Test
    void shouldFormatTheTargetAloneWithoutAChineseSource() throws IOException {
        var source = dir.resolve("chuong5.md");
        Files.writeString(source, "# Chương 3\n\n#### Thành phần\n\nSài hồ nửa cân\n");
        var service = service(llm(text -> text, text -> text));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.FORMAT_FORMULAS)));

        assertThat(fileNames(singleRunDir())).contains("09_format_formulas.md");
        assertThat(report.skippedRefineSteps()).noneMatch(s -> s.contains("no Chinese source"));
    }

    @Test
    void shouldTranslateNumberedListItems() throws IOException {
        var source = dir.resolve("chuong6.md");
        Files.writeString(source, "# 标题\n\n1. 伤寒少阳证。\n\n2. 往来寒热。\n");
        var service = lenient(llm(
                text -> text,
                text -> text.replace("伤寒少阳证", "Chứng thiếu dương").replace("往来寒热", "Hàn nhiệt vãng lai")));

        service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE)));

        assertThat(singleRunDir().resolve("06_translate.md"))
                .content()
                .contains("1. Chứng thiếu dương")
                .contains("2. Hàn nhiệt vãng lai");
    }

    @Test
    void shouldKeepTheOriginalSectionAndReportWhenTheLlmFails() throws IOException {
        var source = dir.resolve("chuong7.md");
        Files.writeString(source, "# 标题\n\n本方用于气分热盛证。\n");
        var service = lenient(llm(text -> text, text -> {
            throw new IllegalStateException("boom");
        }));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        assertThat(singleRunDir().resolve("06_translate.md")).content().contains("本方用于气分热盛证");
        assertThat(report.failedSections()).isEqualTo(1);
        assertThat(report.render()).contains("failed (kept as the original): 1").contains("boom");
    }

    @Test
    void shouldWriteAReportEvenWhenTheRunFails() throws IOException {
        var source = dir.resolve("chuong8.pdf");
        Files.writeString(source, "not a supported source");
        var service = service(llm(text -> text, text -> text));

        assertThatThrownBy(() -> service.run(request(source, LanguageCode.VI, EnumSet.copyOf(StepId.all()))))
                .isInstanceOfSatisfying(TcmRunException.class, e -> {
                    assertThat(e.getCause()).isInstanceOf(IllegalArgumentException.class);
                    assertThat(e.runDir().getParent()).isEqualTo(dir.resolve("out"));
                    assertThat(e.report()).contains("Error: Unsupported source format");
                });

        assertThat(singleRunDir().resolve("report.md"))
                .content()
                .contains("Output: none (the run failed)")
                .contains("Error: Unsupported source format")
                .contains("### 2. read-source (intake) — failed")
                .contains("### 4. scan-source (preprocess) — not run (the run stopped earlier)");
    }

    @Test
    void shouldCreateSeparateRunFolderPerRunAndKeepEarlierFiles() throws IOException {
        var source = dir.resolve("chuong9.md");
        Files.writeString(source, "本方用于气分热盛证。\n");
        var service = lenient(llm(text -> text, text -> text));
        var request = request(source, LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE));

        var first = service.run(request);
        var firstCorrected = Files.readString(first.runDir().resolve("02_correct_text.md"));
        var second = service.run(request);

        assertThat(second.runDir()).isNotEqualTo(first.runDir()).exists();
        assertThat(first.runDir().resolve("02_correct_text.md")).content().isEqualTo(firstCorrected);
    }

    @Test
    void shouldStopBeforeTheNextStepWhenTranslationFailsTheGate() throws IOException {
        var source = dir.resolve("chuong10.md");
        Files.writeString(source, "# 标题\n\n本方用于气分热盛证。\n");
        var service = service(llm(text -> text, text -> {
            throw new IllegalStateException("boom");
        }));

        assertThatThrownBy(() -> service.run(request(
                        source,
                        LanguageCode.VI,
                        EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.EXPORT_DOCX))))
                .isInstanceOf(QualityGateException.class)
                .hasMessageContaining("'translate'");

        var runDir = singleRunDir();
        assertThat(fileNames(runDir))
                .containsExactlyInAnyOrder(
                        "00_source.md",
                        "01_read_source.md",
                        "02_correct_text.md",
                        "03_scan_source.md",
                        "05_load_glossary.md",
                        "06_translate.md",
                        "report.md");
        assertThat(runDir.resolve("report.md"))
                .content()
                .contains("FAIL translate")
                .contains("PASS correct-text");
    }

    @Test
    void shouldStopAtOcrWhenTheLlmReplacesTheChineseText() throws IOException {
        var source = dir.resolve("chuong11.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var llm = llm(text -> "Day la ban dich tieng Viet", text -> text);
        var service = service(llm);

        assertThatThrownBy(() -> service.run(request(source, LanguageCode.VI, EnumSet.copyOf(StepId.all()))))
                .isInstanceOf(QualityGateException.class)
                .hasMessageContaining("'correct-text'");

        assertThat(fileNames(singleRunDir()))
                .containsExactlyInAnyOrder("00_source.md", "01_read_source.md", "02_correct_text.md", "report.md");
    }

    @Test
    void shouldRunTheDoseCheckAsAStepAndKeepItsResultInTheReport() throws IOException {
        var source = dir.resolve("dose.md");
        Files.writeString(source, "# 清热剂\n\n### 白虎汤\n\n石膏30g\n");
        var service = lenient(
                llm(text -> text, text -> text.replace("清热剂", "Bài thuốc").replace("石膏30g", "Thạch cao 20g")));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        assertThat(report.runDir().resolve("11_verify_doses.md")).exists();
        assertThat(report.render()).contains("### 12. verify-doses (qa) — done").contains("## Dose check");
        assertThat(report.finalFile()).hasFileName("10_scan_translation.md");
    }

    @Test
    void shouldSkipTheDoseCheckAndTheHeadingLabelsForAChineseTarget() throws IOException {
        var source = dir.resolve("zh.md");
        Files.writeString(source, "# 清热剂\n\n本方用于气分热盛证。\n");
        var service = lenient(llm(text -> text, text -> text));

        var report = service.run(request(source, LanguageCode.ZH, EnumSet.of(StepId.TRANSLATE)));

        assertThat(report.render())
                .contains("### 8. localize-headings (translate) — skipped")
                .contains("### 12. verify-doses (qa) — skipped")
                .contains("Not run: the target language is Chinese");
        assertThat(fileNames(report.runDir())).doesNotContain("07_localize_headings.md", "11_verify_doses.md");
    }

    private Path singleRunDir() throws IOException {
        try (Stream<Path> children = Files.list(dir.resolve("out"))) {
            var runDirs = children.toList();
            assertThat(runDirs).hasSize(1);
            return runDirs.get(0);
        }
    }

    private static List<String> fileNames(Path runDir) throws IOException {
        try (Stream<Path> children = Files.list(runDir)) {
            return children.map(p -> p.getFileName().toString()).toList();
        }
    }

    @Test
    void shouldCreateOnlyTheChatsOfTheSelectedSteps() throws IOException {
        var source = dir.resolve("book.md");
        Files.writeString(source, "# 章\n\n甲药\n");
        var requested = new java.util.concurrent.CopyOnWriteArrayList<StepId>();
        var chats = StepChats.of(step -> {
            requested.add(step);
            return ConfiguredChat.of((system, user) -> user.replace("甲", "A"));
        });
        var defaults = GatePolicy.defaults();
        var service = new TcmTranslationService(
                chats,
                new GatePolicy(
                        defaults.minSourceHan(),
                        defaults.minTextCorrectHanRetention(),
                        defaults.minStructureSourceHanRetention(),
                        Integer.MAX_VALUE,
                        defaults.minBlockRatio(),
                        defaults.maxBlockRatio(),
                        1.0,
                        defaults.maxFormatTargetLlmFailures()));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        assertThat(report.runDir().resolve("06_translate.md")).exists();
        assertThat(requested).containsExactly(StepId.TRANSLATE);
    }

    private static GatePolicy lenientPolicy() {
        var defaults = GatePolicy.defaults();
        return new GatePolicy(
                defaults.minSourceHan(),
                defaults.minTextCorrectHanRetention(),
                defaults.minStructureSourceHanRetention(),
                Integer.MAX_VALUE,
                defaults.minBlockRatio(),
                defaults.maxBlockRatio(),
                1.0,
                defaults.maxFormatTargetLlmFailures());
    }

    private static StepChats recording(List<StepId> requested, boolean claudeTranslate) {
        return StepChats.of(step -> {
            requested.add(step);
            return ConfiguredChat.of((system, user) -> user, step == StepId.TRANSLATE && claudeTranslate);
        });
    }

    @Test
    void shouldSkipTheEditStepWhenTheTranslationUsesClaude() throws IOException {
        var source = dir.resolve("claude.md");
        Files.writeString(source, "# 章\n\n甲药\n");
        var requested = new java.util.concurrent.CopyOnWriteArrayList<StepId>();
        var service = new TcmTranslationService(recording(requested, true), lenientPolicy());

        var report =
                service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION)));

        assertThat(requested).containsExactly(StepId.TRANSLATE);
        assertThat(fileNames(singleRunDir())).doesNotContain("08_refine_translation.md");
        assertThat(report.skippedRefineSteps()).anyMatch(s -> s.contains("refine-translation: skipped"));
        assertThat(report.render()).contains("Steps: translate").doesNotContain("refine-translation,");
    }

    @Test
    void shouldFailWhenOnlyTheSkippedEditStepWasRequested() throws IOException {
        var source = dir.resolve("claude-only-edit.md");
        Files.writeString(source, "# Chương 1\n\nNội dung\n");
        var service = new TcmTranslationService(recording(new java.util.ArrayList<>(), true), lenientPolicy());

        assertThatThrownBy(() -> service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.REFINE_TRANSLATION))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nothing is left to run");
    }

    @Test
    void shouldStillRunTheEditStepWhenTheTranslationDoesNotUseClaude() throws IOException {
        var source = dir.resolve("other.md");
        Files.writeString(source, "# Chương 1\n\nNội dung\n");
        var requested = new java.util.concurrent.CopyOnWriteArrayList<StepId>();
        var service = new TcmTranslationService(recording(requested, false), lenientPolicy());

        service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.REFINE_TRANSLATION)));

        assertThat(requested).contains(StepId.REFINE_TRANSLATION);
        assertThat(fileNames(singleRunDir())).contains("08_refine_translation.md");
    }

    @Test
    void shouldPutOnlyTheGlossaryTermsOfEachSectionIntoTheTranslationPrompt() throws IOException {
        var source = dir.resolve("glossary.md");
        Files.writeString(source, "# 章\n\n### 白虎汤\n\n石膏30g\n\n### 其他\n\n知母9g\n");
        var glossary = dir.resolve("glossary.csv");
        Files.writeString(
                glossary,
                "source,target,context\n石膏,Thạch cao,vị thuốc\n白虎汤,Bạch hổ thang,\n知母,Tri mẫu,\n甘草,Cam thảo,\n");
        var translatePrompts = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            String system = i.getArgument(0);
            translatePrompts.add(system);
            return i.getArgument(1);
        });
        var service = lenient(llm);
        var request = new TcmTranslationRequest(
                source,
                LanguageCode.VI,
                dir.resolve("out"),
                EnumSet.of(StepId.TRANSLATE),
                new FileGlossarySource(glossary));

        service.run(request);

        assertThat(translatePrompts).anyMatch(p -> p.contains("- 石膏 → Thạch cao (ngữ cảnh: vị thuốc)"));
        assertThat(translatePrompts).anyMatch(p -> p.contains("- 知母 → Tri mẫu") && !p.contains("- 石膏 →"));
        assertThat(translatePrompts).noneMatch(p -> p.contains("- 甘草 →"));
        var run = singleRunDir();
        assertThat(fileNames(run)).contains("05_load_glossary.md", "06_translate.md");
        assertThat(run.resolve("05_load_glossary.md")).content().contains("石膏").doesNotContain("甘草");
    }

    @Test
    void shouldSkipTheGlossaryStepWithoutASource() throws IOException {
        var source = dir.resolve("nogloss.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var service = lenient(llm(text -> text, text -> text));

        service.run(request(source, LanguageCode.EN, EnumSet.of(StepId.TRANSLATE)));

        assertThat(fileNames(singleRunDir())).doesNotContain("05_load_glossary.md");
    }

    @Test
    void shouldUseTheBuiltInGlossaryForVietnameseWithoutAnyGlossaryFile() throws IOException {
        var source = dir.resolve("builtin.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var prompts = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            prompts.add(i.getArgument(0));
            return i.getArgument(1);
        });

        lenient(llm).run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        assertThat(prompts).anyMatch(p -> p.contains("- 石膏 → Thạch cao"));
        assertThat(prompts).anyMatch(p -> p.contains("Không dùng từ \"tễ\""));
        assertThat(singleRunDir().resolve("05_load_glossary.md")).content().contains("石膏");
    }

    @Test
    void shouldLetTheUserGlossaryOverrideTheBuiltInOneAndSkipTheVietnameseRulesForEnglish() throws IOException {
        var source = dir.resolve("override.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var glossary = dir.resolve("mine.csv");
        Files.writeString(glossary, "source,target\n石膏,Gypsum riêng\n");
        var prompts = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            prompts.add(i.getArgument(0));
            return i.getArgument(1);
        });
        var service = lenient(llm);

        service.run(new TcmTranslationRequest(
                source,
                LanguageCode.VI,
                dir.resolve("out"),
                EnumSet.of(StepId.TRANSLATE),
                new FileGlossarySource(glossary)));
        var viPrompts = List.copyOf(prompts);
        prompts.clear();
        service.run(request(source, LanguageCode.EN, EnumSet.of(StepId.TRANSLATE)));

        assertThat(viPrompts).anyMatch(p -> p.contains("- 石膏 → Gypsum riêng") && !p.contains("Thạch cao"));
        assertThat(prompts).noneMatch(p -> p.contains("Không dùng từ \"tễ\""));
    }

    @Test
    void shouldLoadTheGlossaryDirectoryIntoTheRun() throws IOException {
        var source = dir.resolve("directory.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var terms = Files.createDirectories(dir.resolve("terms"));
        Files.writeString(terms.resolve("mine.csv"), "source,target\n石膏,Gypsum riêng\n");
        var request = request(source, LanguageCode.EN, EnumSet.of(StepId.TRANSLATE))
                .withGlossarySource(GlossarySourceUtils.userSource(terms, null));

        lenient(llm(text -> text, text -> text.replace("石膏30g", "Gypsum 30 g").replace("章", "Chapter")))
                .run(request);

        assertThat(singleRunDir().resolve("05_load_glossary.md")).content().contains("Gypsum riêng");
    }

    @Test
    void shouldReportDoseDifferencesWithoutStoppingTheRun() throws IOException {
        var source = dir.resolve("dose.md");
        Files.writeString(source, "# 章\n\n### 白虎汤\n\n石膏30g\n");
        var service = lenient(llm(
                text -> text,
                text -> text.replace("石膏30g", "Thạch cao 3 g")
                        .replace("白虎汤", "Bạch hổ thang")
                        .replace("章", "Chương")));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.EXPORT_DOCX)));

        assertThat(report.outputDocx()).isNotNull().exists();
        assertThat(report.warnings()).isEmpty();
        assertThat(report.render())
                .contains("- Dose check: 1 section(s) have doses that differ")
                .contains("## Dose check")
                .contains("| 白虎汤 | 30 | 3 |");
        assertThat(singleRunDir().resolve("report.md")).content().contains("## Dose check");
    }

    @Test
    void shouldRetryTranslateSegmentsOnlyWhenTheRetryIsServedFromTheLlmCache() {
        var source = dir.resolve("retry.md");
        var steps = EnumSet.of(StepId.TRANSLATE);
        var llm = request(source, LanguageCode.VI, steps);

        assertThat(TcmTranslationService.retryableSteps(llm)).containsExactly("translate");
        assertThat(TcmTranslationService.retryableSteps(llm.withCache(CacheMode.OFF, dir.resolve("c"))))
                .isEmpty();
        assertThat(TcmTranslationService.retryableSteps(llm.withCache(CacheMode.REFRESH, dir.resolve("c"))))
                .isEmpty();
        assertThat(TcmTranslationService.retryableSteps(llm.withTranslationEngine(TranslationEngine.CLAUDE_SKILL)))
                .isEmpty();
        assertThat(TcmTranslationService.retryableSteps(llm.withTranslationEngine(TranslationEngine.CLAUDE_SESSION)))
                .isEmpty();
    }

    @Test
    void shouldCopyTheSourceIntoTheRunFolder() throws IOException {
        var source = dir.resolve("copy.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var service = lenient(llm(text -> text, text -> text));

        service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        assertThat(singleRunDir().resolve("00_source.md")).hasSameTextualContentAs(source);
    }

    @Test
    void shouldFailBeforeAnyStepWhenTheChatOfASelectedStepCannotBeCreated() throws IOException {
        var source = dir.resolve("failfast.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var chat = llm(text -> text, text -> text);
        var service = lenient(StepChats.of(step -> {
            if (step == StepId.REFINE_TRANSLATION) {
                throw new IllegalStateException("no API key for refine-translation");
            }
            return ConfiguredChat.of(chat);
        }));

        assertThatThrownBy(() -> service.run(
                        request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION))))
                .isInstanceOfSatisfying(TcmRunException.class, e -> {
                    assertThat(e.getMessage()).contains("no API key for refine-translation");
                    assertThat(e.report()).doesNotContain("translate (translate) — done");
                });

        assertThat(fileNames(singleRunDir())).containsExactly("report.md");
    }

    @Test
    void shouldFailBeforeAnyStepWhenTheClaudeSkillIsNotConfigured() throws IOException {
        var source = dir.resolve("noskill.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var service = new TcmTranslationService(chats(llm(text -> text, text -> text)), () -> {
            throw new IllegalStateException("skill not configured");
        });
        var request = request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE))
                .withTranslationEngine(TranslationEngine.CLAUDE_SKILL);

        assertThatThrownBy(() -> service.run(request))
                .isInstanceOfSatisfying(
                        TcmRunException.class, e -> assertThat(e.getMessage()).contains("skill not configured"));

        assertThat(fileNames(singleRunDir())).containsExactly("report.md");
    }

    @Test
    void shouldNotCreateTheChatOfAStepThatIsNotSelected() throws IOException {
        var source = dir.resolve("lazy.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var chat = llm(text -> text, text -> text);
        var stepChats = StepChats.of(step -> {
            if (step != StepId.TRANSLATE) {
                throw new IllegalStateException("no API key for " + step.cliName());
            }
            return ConfiguredChat.of(chat);
        });

        var report = lenient(stepChats).run(request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE)));

        assertThat(report.runDir().resolve("06_translate.md")).exists();
        assertThat(report.render()).contains("### 5. rebuild-structure (preprocess) — not selected");
    }

    @Test
    void shouldNotConvertASourceThatIsAlreadyMarkdown() throws IOException {
        var source = dir.resolve("plain.md");
        Files.writeString(source, "# 章\n\n石膏30g\n");
        var service = lenient(llm(text -> text, text -> text));

        var report = service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.EXPORT_DOCX)));

        assertThat(fileNames(singleRunDir()))
                .containsExactlyInAnyOrder(
                        "00_source.md", "01_read_source.md", "12_plain_tieng_Viet.docx", "report.md");
        assertThat(report.outputDocx()).exists();
        assertThat(report.render())
                .contains("### 3. correct-text (preprocess) — not selected")
                .doesNotContain("Already Markdown");
    }

    @Test
    void shouldConvertAPlainTextSourceToMarkdown() throws IOException {
        var source = dir.resolve("plain.txt");
        Files.writeString(source, "石膏30g\n");
        var service = lenient(llm(text -> text, text -> text));

        service.run(request(source, LanguageCode.VI, EnumSet.of(StepId.EXPORT_DOCX)));

        assertThat(fileNames(singleRunDir())).contains("00_source.txt", "01_read_source.md");
    }

    @Test
    void shouldExplainHowToRefreshTheCacheWhenAGateFails() throws IOException {
        var source = cacheSample();
        var service = service(llm(text -> text, text -> text));

        assertThatThrownBy(() -> service.run(cachedRequest(source, CacheMode.ON)))
                .isInstanceOfSatisfying(
                        QualityGateException.class, e -> assertThat(e.report()).contains("--cache refresh"));
        assertThatThrownBy(() -> service.run(cachedRequest(source, CacheMode.OFF)))
                .isInstanceOfSatisfying(
                        QualityGateException.class, e -> assertThat(e.report()).doesNotContain("--cache refresh"));
    }

    @Test
    void shouldForgetTheOldResultWhenARefreshFails() throws IOException {
        var source = cacheSample();
        var onlyTextCorrect = request(source, LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT));
        var cached = onlyTextCorrect.withCache(CacheMode.ON, dir.resolve("cache"));
        var calls = new AtomicInteger();
        labelledLenient(counting(sampleLlm(), calls)).run(cached);
        var firstCalls = calls.get();
        TextChat broken = (system, user) -> {
            throw new IllegalStateException("boom");
        };
        labelledLenient(broken).run(onlyTextCorrect.withCache(CacheMode.REFRESH, dir.resolve("cache")));

        var report = labelledLenient(counting(sampleLlm(), calls)).run(cached);

        assertThat(calls).hasValue(2 * firstCalls);
        assertThat(report.render()).doesNotContain("step output reused");
    }

    @Test
    void shouldTranslateThroughOneClaudeSessionAndReuseItsCachedStep() throws Exception {
        assumeTrue(!System.getProperty("os.name").toLowerCase().contains("win"));
        var script = dir.resolve("claude-stub.sh");
        Files.writeString(script, """
            #!/bin/sh
            cat >/dev/null
            echo call >> "%s/calls.txt"
            echo '{"subtype":"success","is_error":false,"result":"Thang thuoc","total_cost_usd":0.5}'
            """.formatted(dir));
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        var settings = LlmSettings.of("claude-cli", "claude-opus-5.6", "high", null);
        var env = Map.of("CLAUDE_CLI_PATH", script.toString(), "CLAUDE_CLI_TIMEOUT_SECONDS", "20");
        var service = new TcmTranslationService(
                // the step cache key reads the label of the configured chat, which the session never
                // calls
                StepChats.of(step -> new ConfiguredChat(
                        (system, user) -> {
                            throw new AssertionError("No LLM call is expected for " + step);
                        },
                        null,
                        false,
                        "unused-model")),
                GatePolicy.defaults(),
                new ClaudeEngineSettings(
                        () -> {
                            throw new AssertionError("No skill is expected");
                        },
                        () -> ClaudeCliSessionChatModel.create(settings, env::get)));
        var source = Files.writeString(dir.resolve("session.md"), "白虎汤清热生津。\n");
        var request = request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION))
                .withCache(CacheMode.ON, dir.resolve("cache"))
                .withTranslationEngine(TranslationEngine.CLAUDE_SESSION);

        var first = service.run(request);
        var second = service.run(request);

        assertThat(first.steps()).containsExactly(StepId.TRANSLATE);
        assertThat(first.render()).contains("translate (Claude session)", TcmRunReport.CLAUDE_POLISH_SKIP);
        assertThat(second.render()).doesNotContain("translate (Claude session)");
        assertThat(Files.readAllLines(dir.resolve("calls.txt"))).hasSize(1);
    }

    @Test
    void shouldReportTheCostOfASkillRunThatFailed() throws Exception {
        var translator = new ClaudeSkillTranslator(
                (skillName, prompt, system, workDir) -> {
                    throw new LlmSkillFailure("turn limit", new LlmSkillResult("", 0.25, 10, 20, 0), null);
                },
                "my-skill",
                null,
                "model");
        var service = new TcmTranslationService(
                StepChats.of(step -> {
                    throw new AssertionError("No LLM chat is expected for " + step);
                }),
                () -> translator);
        var source = Files.writeString(dir.resolve("skill-failure.md"), "白虎汤清热生津。\n");
        var request = request(source, LanguageCode.VI, EnumSet.of(StepId.TRANSLATE))
                .withTranslationEngine(TranslationEngine.CLAUDE_SKILL);

        assertThatThrownBy(() -> service.run(request))
                .isInstanceOfSatisfying(
                        TcmRunException.class,
                        e -> assertThat(e.report()).contains("translate (Claude skill): cost $0.2500"));
    }
}
