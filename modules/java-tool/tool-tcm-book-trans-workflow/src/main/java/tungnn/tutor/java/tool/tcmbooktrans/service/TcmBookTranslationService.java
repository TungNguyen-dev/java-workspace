package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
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
import tungnn.tutor.java.infra.pipeline.MetricsInterceptor;
import tungnn.tutor.java.infra.pipeline.Pipeline;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.RetryInterceptor;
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
import tungnn.tutor.java.tool.tcmbooktrans.core.step.ExportStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.TextCorrectStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.FormatTargetStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.IngestDocumentStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.LoadStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.PipelineState;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.PolishTargetStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.ScanSourceStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.ScanTargetStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.StepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.StructureSourceStepRunner;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.LlmMarkdownPolisher;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.core.check.DoseCheckUtils;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.CheckpointInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.FallbackInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.GateInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.RunnerStep;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.SkipInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepCaching;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepRecorder;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepReportInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.TcmContextKeys;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.DoseCheckReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookBatchReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookReport;

public class TcmBookTranslationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(TcmBookTranslationService.class);
    private static final int RETRY_ATTEMPTS = 2;
    private static final Duration RETRY_BACKOFF = Duration.ofMillis(500);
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
        if (!request.runs(Step.REFINE_TRANSLATION)) {
            return null;
        }
        var chat = chats.forStep(Step.REFINE_TRANSLATION);
        return chat.maxConcurrency() == null
                ? new LlmMarkdownPolisher(chat.chat())
                : new LlmMarkdownPolisher(chat.chat(), chat.maxConcurrency());
    }

    private static OcrCleanup ocrFor(StepChats chats) {
        var chat = chats.forStep(Step.CLEAN_MARKDOWN);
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
        var context = new PipelineContext(runDir.getFileName().toString()).put(TcmContextKeys.STATE, state);
        try {
            pipelineFor(runners, recorder, stepCaching, gates, retryableSteps(request)).run(context);
        } catch (Exception | Error e) {
            String failureReport = null;
            try {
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
                request.translateEngine(),
                doseCheck(request, state, failure));
    }

    private static DoseCheckReport doseCheck(TcmBookTranslationRequest request, PipelineState state, String failure) {
        if (failure != null) {
            return DoseCheckReport.notRun("the run failed");
        }
        if (request.targetLanguage() == LanguageCode.ZH) {
            return DoseCheckReport.notRun("the target language is Chinese");
        }
        if (state.sourceForCheck() == null) {
            return DoseCheckReport.notRun("no source text to compare with in this run");
        }
        try {
            return DoseCheckReport.of(DoseCheckUtils.compare(state.sourceForCheck(), state.document()));
        } catch (RuntimeException e) {
            return DoseCheckReport.failed(ErrorUtils.describe(e));
        }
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
        runners.put(Step.INGEST_DOCUMENT, new IngestDocumentStepRunner(request.source()));
        runners.put(Step.CONVERT_TO_MARKDOWN, new LoadStepRunner(request.source()));
        runners.put(Step.FLAG_SOURCE_ISSUES, new ScanSourceStepRunner());
        runners.put(Step.RUN_AUTO_QA, new ScanTargetStepRunner());
        if (request.runs(Step.CLEAN_MARKDOWN)) {
            runners.put(Step.CLEAN_MARKDOWN, new TextCorrectStepRunner(() -> ocrFor(chats)));
        }
        if (request.runs(Step.REBUILD_STRUCTURE)) {
            runners.put(Step.REBUILD_STRUCTURE, new StructureSourceStepRunner());
        }
        runners.put(
                Step.LOAD_GLOSSARY,
                translators.glossaryRunner(request.usesClaudeSkill() ? null : glossarySourceFor(request)));
        if (request.runs(Step.TRANSLATE_SEGMENTS)) {
            runners.put(Step.TRANSLATE_SEGMENTS, translators.translateRunner(chats));
        }
        if (request.runs(Step.REFINE_TRANSLATION)) {
            runners.put(Step.REFINE_TRANSLATION, new PolishTargetStepRunner(polisher));
        }
        if (request.runs(Step.FORMAT_TRANSLATION)) {
            runners.put(
                    Step.FORMAT_TRANSLATION,
                    new FormatTargetStepRunner(
                            () -> chats.forStep(Step.FORMAT_TRANSLATION).chat(), new AtomicInteger()));
        }
        if (request.runs(Step.CONVERT_FROM_MARKDOWN)) {
            runners.put(Step.CONVERT_FROM_MARKDOWN, new ExportStepRunner());
        }
        return runners;
    }

    static Set<String> retryableSteps(TcmBookTranslationRequest request) {
        // a retry is only free when the answers of the failed attempt come back from the LLM cache
        return request.cacheMode() == CacheMode.ON && TcmBookTranslators.cachesLlmAnswers(request, Step.TRANSLATE_SEGMENTS)
                ? Set.of(Step.TRANSLATE_SEGMENTS.cliName())
                : Set.of();
    }

    private static Pipeline pipelineFor(
            Map<Step, StepRunner> runners,
            StepRecorder recorder,
            StepCaching caching,
            List<GateResult> gates,
            Set<String> retryableSteps) {
        var builder = Pipeline.builder()
                .intercept(new SkipInterceptor(recorder))
                .intercept(new MetricsInterceptor())
                .intercept(new GateInterceptor(gates))
                .intercept(new StepReportInterceptor(recorder))
                .intercept(new CheckpointInterceptor(caching, recorder))
                .intercept(new FallbackInterceptor())
                .intercept(new RetryInterceptor(
                        RETRY_ATTEMPTS,
                        retryableSteps,
                        e -> e instanceof IOException || e instanceof UncheckedIOException,
                        RETRY_BACKOFF));
        for (var step : Step.values()) {
            var runner = runners.get(step);
            if (runner != null) {
                builder.step(new RunnerStep(runner));
            }
        }
        return builder.build();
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
