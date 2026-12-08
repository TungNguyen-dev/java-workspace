package tungnn.tutor.java.tool.tcmbooktrans.service;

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
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.ErrorUtils;
import tungnn.tutor.java.ai.chat.ChatUsage;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.FileStepCache;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.ClasspathGlossarySource;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.CompositeGlossarySource;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.tcmbooktrans.core.ocr.OcrCleanup;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GatePolicy;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateException;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.CheckDosesStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.ExportStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.TextCorrectStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.FormatTargetStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.LoadStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.PipelineState;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.PolishTargetStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.ScanSourceStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.ScanTargetStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.StepOutcome;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.StepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.StructureSourceStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.LlmMarkdownPolisher;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookBatchReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookReport;

public class TcmBookTranslationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(TcmBookTranslationService.class);
    private static final DateTimeFormatter RUN_DIR_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final StepChats chats;
    private final GatePolicy gatePolicy;
    private final ClaudeEngineSettings engines;

    public TcmBookTranslationService(StepChats chats) {
        this(chats, GatePolicy.defaults());
    }

    public TcmBookTranslationService(StepChats chats, GatePolicy gatePolicy) {
        this(chats, gatePolicy, () -> ClaudeSkillTranslator.fromEnv(System::getenv));
    }

    public TcmBookTranslationService(StepChats chats, Supplier<ClaudeSkillTranslator> skillTranslator) {
        this(chats, GatePolicy.defaults(), skillTranslator);
    }

    public TcmBookTranslationService(
            StepChats chats, GatePolicy gatePolicy, Supplier<ClaudeSkillTranslator> skillTranslator) {
        this(chats, gatePolicy, ClaudeEngineSettings.withSkill(skillTranslator));
    }

    public TcmBookTranslationService(StepChats chats, GatePolicy gatePolicy, ClaudeEngineSettings engines) {
        this.chats = Objects.requireNonNull(chats, "chats must not be null");
        this.gatePolicy = Objects.requireNonNull(gatePolicy, "gatePolicy must not be null");
        this.engines = Objects.requireNonNull(engines, "engines must not be null");
    }

    private static LlmMarkdownPolisher polisherFor(TcmBookTranslationRequest request, StepChats chats) {
        if (!request.runs(Step.POLISH_TARGET)) {
            return null;
        }
        var chat = chats.forStep(Step.POLISH_TARGET);
        return chat.maxConcurrency() == null
                ? new LlmMarkdownPolisher(chat.chat())
                : new LlmMarkdownPolisher(chat.chat(), chat.maxConcurrency());
    }

    private static OcrCleanup ocrFor(StepChats chats) {
        var chat = chats.forStep(Step.TEXT_CORRECT);
        return chat.maxConcurrency() == null
                ? new OcrCleanup(chat.chat())
                : new OcrCleanup(chat.chat(), chat.maxConcurrency());
    }

    private TcmBookTranslationRequest applyEngineRules(TcmBookTranslationRequest request, List<String> skipped) {
        var rules = TcmBookTranslators.rules(request, chats);
        var dropped = rules.dropped();
        if (dropped.isEmpty()) {
            return request;
        }
        var remaining = EnumSet.copyOf(request.steps());
        remaining.removeAll(dropped);
        if (remaining.isEmpty()) {
            throw new IllegalArgumentException(
                    "The " + names(dropped) + " step is " + rules.skipReason() + ", nothing is left to run");
        }
        for (var step : dropped) {
            LOGGER.warn("[{}] Skipped: {}", step.cliName(), rules.skipReason());
            skipped.add(TcmBookTranslators.skipLine(request, step));
        }
        return request.withSteps(remaining);
    }

    private static String names(Set<Step> steps) {
        return steps.stream().map(Step::cliName).collect(Collectors.joining(" and "));
    }

    public TcmBookReport run(TcmBookTranslationRequest requested) throws IOException {
        var skipped = new CopyOnWriteArrayList<String>();
        var request = applyEngineRules(requested, skipped);
        try (var translators = TcmBookTranslators.open(request, engines)) {
            return run(requested, request, skipped, translators);
        }
    }

    private TcmBookReport run(
            TcmBookTranslationRequest requested,
            TcmBookTranslationRequest request,
            List<String> skipped,
            TcmBookTranslators translators)
            throws IOException {
        Files.createDirectories(request.outputDir());
        var runDir = createRunDir(request.outputDir(), "");
        var steps = request.steps();
        LOGGER.info("Run folder: {} (steps: {})", runDir, steps);

        var runChats = chats.withCache(new FileChatCache(request.cacheDir().resolve("llm")), request.cacheMode());
        var stepCaching = new StepCaching(
                new FileStepCache(request.cacheDir().resolve("steps")), request.cacheMode(), runChats, gatePolicy);
        var recorder = new StepRecorder(runChats);
        Map<Step, StepRunner> runners;
        PipelineState state;
        try {
            var base = SourceMarkdownUtils.baseName(request.source());
            for (var step : requested.steps()) {
                if (!request.runs(step)) {
                    var reason = TcmBookTranslators.skipReason(requested);
                    recorder.skip(step, Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
                }
            }
            runners = runnersFor(request, runChats, translators, polisherFor(request, runChats));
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
                                request, state, translators, gates, recorder, failure), e);
            } catch (RuntimeException secondary) {
                e.addSuppressed(secondary);
            }
            if (e instanceof QualityGateException gateFailure) {
                throw failureReport == null ? gateFailure : gateFailure.withReport(failureReport);
            }
            if (e instanceof Error error && !(error instanceof LinkageError)) {
                throw error;
            }
            throw new TcmBookRunException(e, runDir, failureReport);
        }

        var report = buildReport(request, state, translators, gates, recorder, null);
        try {
            Files.writeString(runDir.resolve("report.md"), report.render(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write report.md in {}: {}", runDir, e.getMessage());
        }
        return report;
    }

    public TcmBookBatchReport runAll(List<Path> sources, TcmBookTranslationRequest template) throws IOException {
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
        var items = new ArrayList<TcmBookBatchReport.Item>();
        var usage = new ChatUsage();
        TcmBookBatchReport report;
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
            report = writeBatchReport(new TcmBookBatchReport(
                    batchDir,
                    items,
                    sources.subList(items.size(), sources.size()),
                    usage.calls() == 0 ? null : usage.render("total")));
        }
        return report;
    }

    private TcmBookBatchReport.Item runItem(StepChats fileChats, TcmBookTranslationRequest request) {
        var source = request.source();
        Path runDir;
        String error;
        String failureReport = null;
        Throwable failure;
        try {
            var report = new TcmBookTranslationService(fileChats, gatePolicy, engines).run(request);
            return new TcmBookBatchReport.Succeeded(source, report);
        } catch (QualityGateException e) {
            failure = e;
            runDir = e.runDir();
            error = e.getMessage();
            failureReport = e.report();
        } catch (TcmBookRunException e) {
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
        return new TcmBookBatchReport.Failed(source, runDir, error, failureReport, fileChats.usageTotal());
    }

    private static TcmBookBatchReport writeBatchReport(TcmBookBatchReport report) {
        var file = report.batchDir().resolve(TcmBookBatchReport.FILE_NAME);
        try {
            Files.writeString(file, report.render(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}: {}", file, e.getMessage());
        }
        return report;
    }

    private static String cacheHint(TcmBookTranslationRequest request, Throwable error) {
        var cachedAnswers = request.cacheMode() == CacheMode.ON
                && request.steps().stream()
                        .anyMatch(step -> TcmBookTranslators.cachesLlmAnswers(request, step));
        return cachedAnswers && error instanceof QualityGateException
                ? ". A rerun reuses the cached LLM answers; choose cache mode refresh (--cache refresh) to ask the"
                        + " LLM again"
                : "";
    }

    private static TcmBookRunException setupFailure(
            TcmBookTranslationRequest request, Path runDir, Throwable error) {
        var rendered = "# Translation report: %s%n%n- Error: %s%n- Run folder: %s%n"
                .formatted(request.source().getFileName(), ErrorUtils.describe(error), runDir);
        try {
            Files.writeString(runDir.resolve("report.md"), rendered, StandardCharsets.UTF_8);
        } catch (IOException e) {
            error.addSuppressed(e);
        }
        return new TcmBookRunException(error, runDir, rendered);
    }

    private TcmBookReport buildReport(
            TcmBookTranslationRequest request,
            PipelineState state,
            TcmBookTranslators translators,
            List<GateResult> gates,
            StepRecorder recorder,
            String failure) {
        var usageLines = new ArrayList<>(chats.usageLines());
        var engineUsage = translators.usageLine();
        if (engineUsage != null) {
            usageLines.add(engineUsage);
        }
        var stats = translators.stats();
        return new TcmBookReport(
                state.baseName(),
                request.targetLanguage(),
                failure == null ? state.docx() : null,
                state.current(),
                state.runDir(),
                request.steps(),
                failure,
                state.fixes(),
                stats.translated(),
                stats.failed(),
                stats.firstError(),
                List.copyOf(state.skipped()),
                stats.warnings(),
                List.copyOf(state.suspects()),
                List.copyOf(gates),
                usageLines,
                recorder.build(request.steps()),
                chats.usageTotal(),
                request.translateEngine());
    }

    private static GlossarySource glossarySourceFor(TcmBookTranslationRequest request) {
        if (request.targetLanguage() != LanguageCode.VI) {
            return request.glossarySource();
        }
        if (request.glossarySource() == null) {
            return ClasspathGlossarySource.defaults();
        }
        return new CompositeGlossarySource(List.of(ClasspathGlossarySource.defaults(), request.glossarySource()));
    }

    private static Map<Step, StepRunner> runnersFor(
            TcmBookTranslationRequest request,
            StepChats chats,
            TcmBookTranslators translators,
            LlmMarkdownPolisher polisher) {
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
        runners.put(
                Step.GLOSSARY,
                translators.glossaryRunner(request.usesClaudeSkill() ? null : glossarySourceFor(request)));
        if (request.runs(Step.TRANSLATE)) {
            runners.put(Step.TRANSLATE, translators.translateRunner(chats));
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

    private static String writeFailureReport(TcmBookReport report, Throwable failure) {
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
