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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.meddoc.core.ErrorUtils;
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
import tungnn.tutor.java.tool.meddoc.core.translate.LlmMarkdownTranslator;
import tungnn.tutor.java.tool.meddoc.llm.StepChats;
import tungnn.tutor.java.tool.meddoc.service.report.MedDocReport;

public class MedDocTranslationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MedDocTranslationService.class);
    private static final DateTimeFormatter RUN_DIR_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final StepChats chats;
    private final GatePolicy gatePolicy;

    public MedDocTranslationService(StepChats chats) {
        this(chats, GatePolicy.defaults());
    }

    public MedDocTranslationService(StepChats chats, GatePolicy gatePolicy) {
        this.chats = Objects.requireNonNull(chats, "chats must not be null");
        this.gatePolicy = Objects.requireNonNull(gatePolicy, "gatePolicy must not be null");
    }

    private static LlmMarkdownTranslator translatorFor(MedDocTranslationRequest request, StepChats chats) {
        if (!request.runs(Step.TRANSLATE)) {
            // Only its counters are read when the translate step is not selected
            return LlmMarkdownTranslator.of(
                    (system, user) -> {
                        throw new IllegalStateException("The translate step is not selected");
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

    private MedDocTranslationRequest applyClaudeRule(MedDocTranslationRequest request, List<String> skipped) {
        if (!request.runs(Step.POLISH_TARGET) || !chats.usesClaude(Step.TRANSLATE)) {
            return request;
        }
        var remaining = EnumSet.copyOf(request.steps());
        remaining.remove(Step.POLISH_TARGET);
        if (remaining.isEmpty()) {
            throw new IllegalArgumentException(
                    "The polish-target step is skipped because the translation uses Claude, nothing is left to run");
        }
        LOGGER.warn("[polish-target] Skipped: the translation step uses Claude");
        skipped.add("polish-target: skipped because the translation uses Claude");
        return request.withSteps(remaining);
    }

    public MedDocReport run(MedDocTranslationRequest requested) throws IOException {
        var skipped = new CopyOnWriteArrayList<String>();
        var request = applyClaudeRule(requested, skipped);
        Files.createDirectories(request.outputDir());
        var runDir = createRunDir(request.outputDir());
        var steps = request.steps();
        LOGGER.info("Run folder: {} (steps: {})", runDir, steps);

        var runChats = chats.withCache(new FileChatCache(request.cacheDir().resolve("llm")), request.cacheMode());
        var stepCaching = new StepCaching(
                new FileStepCache(request.cacheDir().resolve("steps")), request.cacheMode(), runChats, gatePolicy);
        var recorder = new StepRecorder(runChats);
        LlmMarkdownTranslator translator;
        Map<Step, StepRunner> runners;
        PipelineState state;
        try {
            var base = SourceMarkdownUtils.baseName(request.source());
            if (requested.runs(Step.POLISH_TARGET) && !request.runs(Step.POLISH_TARGET)) {
                recorder.skip(Step.POLISH_TARGET, "Skipped because the translation uses Claude");
            }
            translator = translatorFor(request, runChats);
            runners = runnersFor(request, runChats, translator, polisherFor(request, runChats));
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
                        writeFailureReport(buildReport(request, state, translator, gates, recorder, failure), e);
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

        var report = buildReport(request, state, translator, gates, recorder, null);
        try {
            Files.writeString(runDir.resolve("report.md"), report.render(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write report.md in {}: {}", runDir, e.getMessage());
        }
        return report;
    }

    private static String cacheHint(MedDocTranslationRequest request, Throwable error) {
        var cachedAnswers = request.cacheMode() == CacheMode.ON
                && request.steps().stream().anyMatch(Step::usesLlm);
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
            String failure) {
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
                chats.usageLines(),
                recorder.build(request.steps()),
                chats.usageTotal());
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
            LlmMarkdownTranslator polisher) {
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
        runners.put(Step.GLOSSARY, new GlossaryStepRunner(glossarySourceFor(request)));
        if (request.runs(Step.TRANSLATE)) {
            runners.put(Step.TRANSLATE, new TranslateStepRunner(translator));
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

    private static Path createRunDir(Path outputDir) throws IOException {
        var stamp = LocalDateTime.now().format(RUN_DIR_FORMAT);
        for (int attempt = 0; ; attempt++) {
            var dir = outputDir.resolve(attempt == 0 ? stamp : stamp + "_" + attempt);
            try {
                return Files.createDirectory(dir);
            } catch (FileAlreadyExistsException e) {
                // another run took this name within the same second
            }
        }
    }
}
