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
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.ChatUsage;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.infra.pipeline.MetricsInterceptor;
import tungnn.tutor.java.infra.pipeline.Pipeline;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.RetryInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.FileStepCache;
import tungnn.tutor.java.tool.tcmbooktrans.core.ocr.OcrCleanup;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GatePolicy;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateException;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.LlmMarkdownPolisher;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.CheckpointInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.FallbackInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.GateInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.SkipInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepCaching;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepRecorder;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepReportInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.TcmContextKeys;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.WorkflowPipelineStep;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.DoseCheckReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookBatchReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookReport;
import tungnn.tutor.java.tool.tcmbooktrans.step.CleanMarkdownStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.ConvertFromMarkdownStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.ConvertToMarkdownStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.FlagSourceIssuesStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.FormatTranslationStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.IngestDocumentStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.LoadGlossaryStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.PipelineState;
import tungnn.tutor.java.tool.tcmbooktrans.step.RebuildStructureStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.RefineTranslationStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.RunAutoQaStep;
import tungnn.tutor.java.tool.tcmbooktrans.step.WorkflowStep;
import tungnn.tutor.java.tool.tcmbooktrans.utils.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.utils.RunFailureUtils;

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

    public TcmBookReport run(TcmBookTranslationRequest requested) throws IOException {
        var selection = StepSelection.of(requested, chats);
        var request = selection.applyTo(requested);
        try (var translators = TcmBookTranslators.open(request, engines)) {
            return run(request, selection, translators);
        }
    }

    private TcmBookReport run(
            TcmBookTranslationRequest request, StepSelection selection, TcmBookTranslators translators)
            throws IOException {
        Files.createDirectories(request.outputDir());
        var runDir = createRunDir(request.outputDir(), "");
        LOGGER.info("Run folder: {} (steps: {})", runDir, request.steps());

        var runChats = chats.withCache(new FileChatCache(request.cacheDir().resolve("llm")), request.cacheMode());
        var stepCaching = new StepCaching(
                new FileStepCache(request.cacheDir().resolve("steps")), request.cacheMode(), runChats, gatePolicy);
        var recorder = new StepRecorder(runChats);
        selection.recordSkips(recorder);
        List<WorkflowStep> steps;
        PipelineState state;
        try {
            steps = stepsFor(request, runChats, translators);
            state = new PipelineState(
                    runDir,
                    SourceMarkdownUtils.baseName(request.source()),
                    request.targetLanguage(),
                    request.steps(),
                    gatePolicy,
                    new CopyOnWriteArrayList<>(selection.skipLines()));
            state.setClaudeSkill(request.usesClaudeSkill());
            // a selected step that cannot be set up (missing key, missing skill) stops the run before any step
            steps.stream().filter(step -> step.selected(state)).forEach(WorkflowStep::prepare);
        } catch (RuntimeException | LinkageError e) {
            throw RunFailureUtils.setupFailure(request, runDir, e);
        }
        var gates = new ArrayList<GateResult>();
        var context = new PipelineContext(runDir.getFileName().toString()).put(TcmContextKeys.STATE, state);
        try {
            pipelineFor(steps, recorder, stepCaching, gates, retryableSteps(request))
                    .run(context);
        } catch (Exception | Error e) {
            String failureReport = null;
            try {
                var failure = ErrorUtils.describe(e) + RunFailureUtils.cacheHint(request, e);
                failureReport = RunFailureUtils.writeFailureReport(
                        buildReport(request, state, translators, gates, recorder, failure), e);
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
        var missing =
                sources.stream().filter(source -> !Files.isRegularFile(source)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Input files not found: " + missing);
        }
        // a request that can never run is rejected here, before an empty batch folder is left behind
        StepSelection.of(template, chats);
        Files.createDirectories(template.outputDir());
        var batchDir = createRunDir(template.outputDir(), "batch_");
        var items = new ArrayList<TcmBookBatchReport.Item>();
        var usage = new ChatUsage();
        TcmBookBatchReport report;
        try {
            for (var i = 0; i < sources.size(); i++) {
                var source = sources.get(i);
                LOGGER.info("Batch file {}/{}: {}", i + 1, sources.size(), source.getFileName());
                var fileDir = batchDir.resolve("%02d-%s"
                        .formatted(i + 1, SourceMarkdownUtils.baseName(source).strip()));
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
                DoseCheckReport.from(request.targetLanguage(), state, failure));
    }

    private static List<WorkflowStep> stepsFor(
            TcmBookTranslationRequest request, StepChats chats, TcmBookTranslators translators) {
        return List.of(
                new IngestDocumentStep(request.source()),
                new ConvertToMarkdownStep(request.source()),
                new CleanMarkdownStep(() -> OcrCleanup.of(chats.forStep(Step.CLEAN_MARKDOWN))),
                new FlagSourceIssuesStep(),
                new RebuildStructureStep(),
                new LoadGlossaryStep(request.glossarySource()),
                translators.translateStep(chats),
                new RefineTranslationStep(() -> LlmMarkdownPolisher.of(chats.forStep(Step.REFINE_TRANSLATION))),
                new FormatTranslationStep(
                        () -> chats.forStep(Step.FORMAT_TRANSLATION).chat(), new AtomicInteger()),
                new RunAutoQaStep(),
                new ConvertFromMarkdownStep());
    }

    static Set<String> retryableSteps(TcmBookTranslationRequest request) {
        // a retry is only free when the answers of the failed attempt come back from the LLM cache
        return request.cacheMode() == CacheMode.ON
                        && TcmBookTranslators.cachesLlmAnswers(request, Step.TRANSLATE_SEGMENTS)
                ? Set.of(Step.TRANSLATE_SEGMENTS.cliName())
                : Set.of();
    }

    private static Pipeline pipelineFor(
            List<WorkflowStep> steps,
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
        steps.forEach(step -> builder.step(new WorkflowPipelineStep(step)));
        return builder.build();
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
