package tungnn.tutor.java.tool.meddoc.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.meddoc.core.ErrorUtils;
import tungnn.tutor.java.ai.chat.ChatUsage;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.ai.client.ClaudeCliSessionChat;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.cache.FileStepCache;
import tungnn.tutor.java.tool.meddoc.core.glossary.ClasspathGlossarySource;
import tungnn.tutor.java.tool.meddoc.core.glossary.CompositeGlossarySource;
import tungnn.tutor.java.tool.meddoc.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.meddoc.core.ocr.OcrCleanup;
import tungnn.tutor.java.tool.meddoc.core.quality.GatePolicy;
import tungnn.tutor.java.tool.meddoc.core.quality.GateResult;
import tungnn.tutor.java.tool.meddoc.core.quality.QualityGateException;
import tungnn.tutor.java.tool.meddoc.core.step.CheckDosesStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.ClaudeSkillTranslateStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.ExportStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.TextCorrectStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.FormatTargetStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.GlossaryStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.LoadStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.PipelineState;
import tungnn.tutor.java.tool.meddoc.core.step.PolishTargetStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.ScanSourceStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.ScanTargetStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.StepOutcome;
import tungnn.tutor.java.tool.meddoc.core.step.StepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.StructureSourceStepRunner;
import tungnn.tutor.java.tool.meddoc.core.step.TranslateStepRunner;
import tungnn.tutor.java.tool.meddoc.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.meddoc.core.translate.LlmMarkdownTranslator;
import tungnn.tutor.java.tool.meddoc.llm.ChatSpecUtils;
import tungnn.tutor.java.tool.meddoc.llm.StepChats;
import tungnn.tutor.java.tool.meddoc.service.report.MedDocBatchReport;
import tungnn.tutor.java.tool.meddoc.service.report.MedDocReport;

public class MedDocTranslationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MedDocTranslationService.class);
    private static final DateTimeFormatter RUN_DIR_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final StepChats chats;
    private final GatePolicy gatePolicy;
    private final Supplier<ClaudeSkillTranslator> skillTranslator;
    private final Supplier<ClaudeCliOptions> sessionOptions;

    public MedDocTranslationService(StepChats chats) {
        this(chats, GatePolicy.defaults());
    }

    public MedDocTranslationService(StepChats chats, GatePolicy gatePolicy) {
        this(chats, gatePolicy, () -> ClaudeSkillTranslator.fromEnv(System::getenv));
    }

    public MedDocTranslationService(StepChats chats, Supplier<ClaudeSkillTranslator> skillTranslator) {
        this(chats, GatePolicy.defaults(), skillTranslator);
    }

    public MedDocTranslationService(
            StepChats chats, GatePolicy gatePolicy, Supplier<ClaudeSkillTranslator> skillTranslator) {
        this(chats, gatePolicy, skillTranslator, () -> ChatSpecUtils.claudeSessionOptions(System::getenv, null, null));
    }

    public MedDocTranslationService(
            StepChats chats,
            GatePolicy gatePolicy,
            Supplier<ClaudeSkillTranslator> skillTranslator,
            Supplier<ClaudeCliOptions> sessionOptions) {
        this.sessionOptions = Objects.requireNonNull(sessionOptions, "sessionOptions must not be null");
        this.chats = Objects.requireNonNull(chats, "chats must not be null");
        this.gatePolicy = Objects.requireNonNull(gatePolicy, "gatePolicy must not be null");
        this.skillTranslator = Objects.requireNonNull(skillTranslator, "skillTranslator must not be null");
    }

    private static LlmMarkdownTranslator translatorFor(MedDocTranslationRequest request, StepChats chats) {
        if (!request.runs(Step.TRANSLATE) || request.usesClaudeSkill()) {
            // Only its counters are read when the LLM does not translate
            return LlmMarkdownTranslator.of(
                    (system, user) -> {
                        throw new IllegalStateException("The LLM translation is not selected");
                    },
                    1);
        }
        var chat = chats.forStep(Step.TRANSLATE);
        return chat.maxConcurrency() == null
                ? new LlmMarkdownTranslator(chat.chat())
                : LlmMarkdownTranslator.of(chat.chat(), chat.maxConcurrency());
    }

    private static LlmMarkdownTranslator polisherFor(MedDocTranslationRequest request, StepChats chats) {
        if (!request.runs(Step.POLISH_TARGET)) {
            return null;
        }
        var chat = chats.forStep(Step.POLISH_TARGET);
        return LlmMarkdownTranslator.polisher(
                chat.chat(),
                chat.maxConcurrency() == null ? LlmMarkdownTranslator.DEFAULT_CONCURRENCY : chat.maxConcurrency());
    }

    private static OcrCleanup ocrFor(StepChats chats) {
        var chat = chats.forStep(Step.TEXT_CORRECT);
        return chat.maxConcurrency() == null
                ? new OcrCleanup(chat.chat())
                : new OcrCleanup(chat.chat(), chat.maxConcurrency());
    }

    private MedDocTranslationRequest applyEngineRules(MedDocTranslationRequest request, List<String> skipped) {
        var dropped = EnumSet.noneOf(Step.class);
        if (request.usesClaudeSkill()) {
            // the skill repairs the OCR errors and its translation needs no polishing
            dropped.add(Step.TEXT_CORRECT);
            dropped.add(Step.POLISH_TARGET);
        } else if (request.runs(Step.POLISH_TARGET)
                && (request.usesClaudeSession() || chats.usesClaude(Step.TRANSLATE))) {
            dropped.add(Step.POLISH_TARGET);
        }
        dropped.retainAll(request.steps());
        if (dropped.isEmpty()) {
            return request;
        }
        var remaining = EnumSet.copyOf(request.steps());
        remaining.removeAll(dropped);
        if (remaining.isEmpty()) {
            throw new IllegalArgumentException("The " + names(dropped) + " step is " + skipReason(request)
                    + ", nothing is left to run");
        }
        for (var step : dropped) {
            LOGGER.warn("[{}] Skipped: {}", step.cliName(), skipReason(request));
            skipped.add(request.usesClaudeSkill()
                    ? step.cliName() + ": " + MedDocReport.CLAUDE_SKILL_SKIP
                    : MedDocReport.CLAUDE_POLISH_SKIP);
        }
        return request.withSteps(remaining);
    }

    private static String skipReason(MedDocTranslationRequest request) {
        return request.usesClaudeSkill()
                ? MedDocReport.CLAUDE_SKILL_SKIP
                : "skipped because the translation uses Claude";
    }

    private static String names(Set<Step> steps) {
        return steps.stream().map(Step::cliName).collect(Collectors.joining(" and "));
    }

    public MedDocReport run(MedDocTranslationRequest requested) throws IOException {
        var skipped = new CopyOnWriteArrayList<String>();
        var request = applyEngineRules(requested, skipped);
        if (!request.usesClaudeSession()) {
            return run(requested, request, skipped, null);
        }
        // one session per document, closed when the document is done
        try (var sessionChat = new ClaudeCliSessionChat(sessionOptions.get())) {
            return run(requested, request, skipped, sessionChat);
        }
    }

    private MedDocReport run(
            MedDocTranslationRequest requested,
            MedDocTranslationRequest request,
            List<String> skipped,
            ClaudeCliSessionChat sessionChat)
            throws IOException {
        var sessionUsage = new ChatUsage();
        Files.createDirectories(request.outputDir());
        var runDir = createRunDir(request.outputDir(), "");
        var steps = request.steps();
        LOGGER.info("Run folder: {} (steps: {})", runDir, steps);

        var runChats = chats.withCache(new FileChatCache(request.cacheDir().resolve("llm")), request.cacheMode());
        var stepCaching = new StepCaching(
                new FileStepCache(request.cacheDir().resolve("steps")), request.cacheMode(), runChats, gatePolicy);
        var recorder = new StepRecorder(runChats);
        var skillUsage = new AtomicReference<String>();
        LlmMarkdownTranslator translator;
        Map<Step, StepRunner> runners;
        PipelineState state;
        try {
            var base = SourceMarkdownUtils.baseName(request.source());
            for (var step : requested.steps()) {
                if (!request.runs(step)) {
                    var reason = skipReason(requested);
                    recorder.skip(step, Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
                }
            }
            translator = sessionChat == null
                    ? translatorFor(request, runChats)
                    : LlmMarkdownTranslator.session(new MeteringChat(sessionChat, sessionUsage));
            var engineKey = sessionChat == null
                    ? null
                    : "claude-session|" + sessionChat.options().model() + "|"
                            + sessionChat.options().effort();
            runners = runnersFor(request, runChats, translator, polisherFor(request, runChats), engineKey);
            if (request.usesClaudeSkill()) {
                runners.put(
                        Step.TRANSLATE, new ClaudeSkillTranslateStepRunner(skillTranslator.get(), skillUsage));
            }
            state = new PipelineState(runDir, base, request.targetLanguage(), steps, gatePolicy, skipped);
        } catch (RuntimeException | LinkageError e) {
            throw setupFailure(request, runDir, e);
        }
        var gates = new ArrayList<GateResult>();
        try {
            for (var step : Step.values()) {
                var runner = runners.get(step);
                if (runner != null) {
                    runStep(runner, state, recorder, gates, stepCaching);
                }
            }
        } catch (IOException | RuntimeException | Error e) {
            String failureReport = null;
            try {
                recorder.fail(e);
                var failure = ErrorUtils.describe(e) + cacheHint(request, e);
                failureReport =
                        writeFailureReport(buildReport(
                                request, state, translator, gates, recorder, usageLine(skillUsage, sessionUsage), failure), e);
            } catch (RuntimeException secondary) {
                e.addSuppressed(secondary);
            }
            if (e instanceof QualityGateException gateFailure) {
                throw failureReport == null ? gateFailure : gateFailure.withReport(failureReport);
            }
            if (e instanceof Error error && !(error instanceof LinkageError)) {
                throw error;
            }
            throw new MedDocRunException(e, runDir, failureReport);
        }

        var report = buildReport(request, state, translator, gates, recorder, usageLine(skillUsage, sessionUsage), null);
        try {
            Files.writeString(runDir.resolve("report.md"), report.render(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write report.md in {}: {}", runDir, e.getMessage());
        }
        return report;
    }

    private static String usageLine(AtomicReference<String> skillUsage, ChatUsage sessionUsage) {
        if (skillUsage.get() != null) {
            return skillUsage.get();
        }
        return sessionUsage.calls() == 0 ? null : sessionUsage.render("translate (Claude session)");
    }

    public MedDocBatchReport runAll(List<Path> sources, MedDocTranslationRequest template) throws IOException {
        if (sources == null || sources.isEmpty()) {
            throw new IllegalArgumentException("sources must not be empty");
        }
        var missing = sources.stream().filter(source -> !Files.isRegularFile(source)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Input files not found: " + missing);
        }
        // a request that can never run is rejected here, before an empty batch folder is left behind
        applyEngineRules(template, new ArrayList<>());
        Files.createDirectories(template.outputDir());
        var batchDir = createRunDir(template.outputDir(), "batch_");
        var items = new ArrayList<MedDocBatchReport.Item>();
        var usage = new ChatUsage();
        MedDocBatchReport report;
        try {
            for (var i = 0; i < sources.size(); i++) {
                var source = sources.get(i);
                LOGGER.info("Batch file {}/{}: {}", i + 1, sources.size(), source.getFileName());
                var fileDir = batchDir.resolve("%02d-%s".formatted(i + 1, SourceMarkdownUtils.baseName(source).strip()));
                // usage counters are cumulative per StepChats, each file needs its own to report only its calls
                var fileChats = chats.withFreshUsage();
                try {
                    items.add(runItem(fileChats, template.withSource(source).withOutputDir(fileDir)));
                } finally {
                    usage.add(fileChats.totalUsage());
                }
            }
        } finally {
            // also written when the batch stops early, so the finished files stay accounted for
            report = writeBatchReport(new MedDocBatchReport(
                    batchDir,
                    items,
                    sources.subList(items.size(), sources.size()),
                    usage.calls() == 0 ? null : usage.render("total")));
        }
        return report;
    }

    private MedDocBatchReport.Item runItem(StepChats fileChats, MedDocTranslationRequest request) {
        var source = request.source();
        Path runDir;
        String error;
        String failureReport = null;
        Throwable failure;
        try {
            var report = new MedDocTranslationService(fileChats, gatePolicy, skillTranslator, sessionOptions).run(request);
            return new MedDocBatchReport.Succeeded(source, report);
        } catch (QualityGateException e) {
            failure = e;
            runDir = e.runDir();
            error = e.getMessage();
            failureReport = e.report();
        } catch (MedDocRunException e) {
            failure = e;
            runDir = e.runDir();
            error = e.getMessage();
            failureReport = e.report();
        } catch (IOException | RuntimeException | StackOverflowError e) {
            failure = e;
            runDir = request.outputDir();
            error = ErrorUtils.describe(e);
        }
        LOGGER.error("Batch file {} failed: {}", source.getFileName(), error, failure);
        return new MedDocBatchReport.Failed(source, runDir, error, failureReport, fileChats.usageTotal());
    }

    private static MedDocBatchReport writeBatchReport(MedDocBatchReport report) {
        var file = report.batchDir().resolve(MedDocBatchReport.FILE_NAME);
        try {
            Files.writeString(file, report.render(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}: {}", file, e.getMessage());
        }
        return report;
    }

    private static String cacheHint(MedDocTranslationRequest request, Throwable error) {
        var cachedAnswers = request.cacheMode() == CacheMode.ON
                && request.steps().stream()
                        .anyMatch(step -> step.usesLlm()
                        && !(step == Step.TRANSLATE && (request.usesClaudeSkill() || request.usesClaudeSession())));
        return cachedAnswers && error instanceof QualityGateException
                ? ". A rerun reuses the cached LLM answers; choose cache mode refresh (--cache refresh) to ask the"
                        + " LLM again"
                : "";
    }

    private static MedDocRunException setupFailure(
            MedDocTranslationRequest request, Path runDir, Throwable error) {
        var rendered = "# Translation report: %s%n%n- Error: %s%n- Run folder: %s%n"
                .formatted(request.source().getFileName(), ErrorUtils.describe(error), runDir);
        try {
            Files.writeString(runDir.resolve("report.md"), rendered, StandardCharsets.UTF_8);
        } catch (IOException e) {
            error.addSuppressed(e);
        }
        return new MedDocRunException(error, runDir, rendered);
    }

    private MedDocReport buildReport(
            MedDocTranslationRequest request,
            PipelineState state,
            LlmMarkdownTranslator translator,
            List<GateResult> gates,
            StepRecorder recorder,
            String skillUsage,
            String failure) {
        var usageLines = new ArrayList<>(chats.usageLines());
        if (skillUsage != null) {
            usageLines.add(skillUsage);
        }
        return new MedDocReport(
                state.baseName(),
                request.targetLanguage(),
                failure == null ? state.docx() : null,
                state.current(),
                state.runDir(),
                request.steps(),
                failure,
                state.fixes(),
                translator.successCount(),
                translator.failureCount(),
                translator.firstError(),
                List.copyOf(state.skipped()),
                translator.warnings(),
                List.copyOf(state.suspects()),
                List.copyOf(gates),
                usageLines,
                recorder.build(request.steps()),
                chats.usageTotal(),
                request.translateEngine());
    }

    private static GlossarySource glossarySourceFor(MedDocTranslationRequest request) {
        if (request.targetLanguage() != LanguageCode.VI) {
            return request.glossarySource();
        }
        if (request.glossarySource() == null) {
            return ClasspathGlossarySource.defaults();
        }
        return new CompositeGlossarySource(List.of(ClasspathGlossarySource.defaults(), request.glossarySource()));
    }

    private static Map<Step, StepRunner> runnersFor(
            MedDocTranslationRequest request,
            StepChats chats,
            LlmMarkdownTranslator translator,
            LlmMarkdownTranslator polisher,
            String engineKey) {
        var runners = new EnumMap<Step, StepRunner>(Step.class);
        runners.put(Step.LOAD, new LoadStepRunner(request.source()));
        runners.put(Step.SCAN_SOURCE, new ScanSourceStepRunner());
        runners.put(Step.SCAN_TARGET, new ScanTargetStepRunner());
        if (request.runs(Step.CHECK_DOSES)) {
            runners.put(Step.CHECK_DOSES, new CheckDosesStepRunner());
        }
        if (request.runs(Step.TEXT_CORRECT)) {
            runners.put(Step.TEXT_CORRECT, new TextCorrectStepRunner(() -> ocrFor(chats)));
        }
        if (request.runs(Step.STRUCTURE_SOURCE)) {
            runners.put(Step.STRUCTURE_SOURCE, new StructureSourceStepRunner());
        }
        if (request.usesClaudeSkill()) {
            // the skill gets no glossary, so loading one would only mislead the report
            runners.put(Step.GLOSSARY, new GlossaryStepRunner(null, "the translation uses the Claude skill"));
        } else {
            runners.put(Step.GLOSSARY, new GlossaryStepRunner(glossarySourceFor(request)));
        }
        if (request.runs(Step.TRANSLATE)) {
            runners.put(Step.TRANSLATE, new TranslateStepRunner(translator, engineKey));
        }
        if (request.runs(Step.POLISH_TARGET)) {
            runners.put(Step.POLISH_TARGET, new PolishTargetStepRunner(polisher));
        }
        if (request.runs(Step.FORMAT_TARGET)) {
            runners.put(
                    Step.FORMAT_TARGET,
                    new FormatTargetStepRunner(
                            () -> chats.forStep(Step.FORMAT_TARGET).chat(), new AtomicInteger()));
        }
        if (request.runs(Step.EXPORT)) {
            runners.put(Step.EXPORT, new ExportStepRunner());
        }
        return runners;
    }

    private static void runStep(
            StepRunner runner,
            PipelineState state,
            StepRecorder recorder,
            List<GateResult> gates,
            StepCaching caching)
            throws IOException {
        var step = runner.step();
        var skipReason = runner.skipReason(state);
        if (skipReason.isPresent()) {
            var reason = skipReason.get();
            if (step.selectable()) {
                state.skipped().add(step.cliName() + ": " + reason);
            }
            recorder.skip(step, Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
            return;
        }
        LOGGER.info("[{}] {}", step.cliName(), runner.description(state));
        recorder.begin(step.cliName(), step, state.document());
        var key = caching.keyOf(runner, state);
        var cached = key.flatMap(k -> caching.find(step, k));
        StepOutcome outcome;
        if (cached.isPresent()) {
            LOGGER.info("[{}] Reusing the cached output", step.cliName());
            outcome = runner.replay(state, cached.get());
            recorder.cacheHit();
        } else {
            var skippedFrom = state.skipped().size();
            outcome = runBestEffort(runner, state);
            if (key.isPresent()) {
                caching.save(runner, state, key.get(), outcome, skippedFrom);
            }
        }
        check(
                gates,
                state.runDir(),
                recorder.finish(outcome.gate(), outcome.document(), outcome.output(), outcome.details()));
    }

    private static StepOutcome runBestEffort(StepRunner runner, PipelineState state) throws IOException {
        var step = runner.step();
        if (!step.bestEffort()) {
            return runner.run(state);
        }
        var documentBefore = state.document();
        var fileBefore = state.current();
        StepOutcome outcome;
        try {
            outcome = runner.run(state);
        } catch (IOException | RuntimeException e) {
            var reason = ErrorUtils.describe(e);
            return discard(state, step, documentBefore, fileBefore, new GateResult(
                            step.cliName(), List.of("the step failed: " + reason), List.of(), false), null, List.of());
        }
        if (outcome.gate() == null || outcome.gate().passed()) {
            return outcome;
        }
        return discard(state, step, documentBefore, fileBefore, outcome.gate(), outcome.output(), outcome.details());
    }

    private static StepOutcome discard(
            PipelineState state,
            Step step,
            MarkdownDocument documentBefore,
            Path fileBefore,
            GateResult gate,
            Path output,
            List<String> details) {
        state.revertTo(documentBefore, fileBefore);
        state.skipped()
                .add(step.cliName() + ": output discarded, the previous result is kept ("
                        + String.join("; ", gate.problems()) + ")");
        LOGGER.warn("[{}] Output discarded, continuing with the previous result", step.cliName());
        return new StepOutcome(gate.asWarning(), documentBefore, output, details);
    }

    private static void check(List<GateResult> gates, Path runDir, GateResult result) {
        gates.add(result);
        LOGGER.info("Gate {}", result.render());
        if (result.warning()) {
            LOGGER.warn("Gate {}", result.render());
        } else if (!result.passed()) {
            throw new QualityGateException(result, runDir);
        }
    }

    private static String writeFailureReport(MedDocReport report, Throwable failure) {
        var rendered = report.render();
        try {
            Files.writeString(report.runDir().resolve("report.md"), rendered, StandardCharsets.UTF_8);
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
        return rendered;
    }

    private static Path createRunDir(Path outputDir, String prefix) throws IOException {
        var stamp = LocalDateTime.now().format(RUN_DIR_FORMAT);
        for (int attempt = 0; ; attempt++) {
            var dir = outputDir.resolve(prefix + (attempt == 0 ? stamp : stamp + "_" + attempt));
            try {
                return Files.createDirectory(dir);
            } catch (FileAlreadyExistsException e) {
                // another run took this name within the same second
            }
        }
    }
}
