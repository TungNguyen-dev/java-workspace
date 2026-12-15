package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.CachedStep;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.tcmbooktrans.core.format.TcmFormatPipelines;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.TcmBookTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.utils.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.utils.StepDetailsUtils;

public final class TranslateSegmentsStep implements WorkflowStep {

    private static final String WORK_DIR = "claude-skill";
    private static final String SOURCE_FILE = "source.md";
    private static final String OUTPUT_FILE = "translated.md";

    private final TranslationService translationService;
    private final Supplier<TcmBookTranslator> translatorSource;
    private final AtomicReference<TranslationStats> stats;
    private final AtomicReference<String> usage;
    private TcmBookTranslator translator;

    public TranslateSegmentsStep(
            TranslationService translationService,
            Supplier<TcmBookTranslator> translatorSource,
            AtomicReference<TranslationStats> stats,
            AtomicReference<String> usage) {
        this.translationService = translationService;
        this.translatorSource = translatorSource;
        this.stats = stats;
        this.usage = usage;
    }

    @Override
    public void prepare() {
        translator();
    }

    private TcmBookTranslator translator() {
        // created on first use: the Claude skill reads its settings from the environment, and an
        // unselected step must not fail the run
        if (translator == null) {
            translator = translatorSource.get();
        }
        return translator;
    }

    @Override
    public Step step() {
        return Step.TRANSLATE_SEGMENTS;
    }

    @Override
    public String description(PipelineState state) {
        return "Translating to " + state.target().languageName() + translator().description();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        state.setSourceForCheck(before);
        var keepsWorkDir = translator().keepsWorkFiles();
        var workDir = keepsWorkDir
                ? Files.createDirectories(state.runDir().resolve(WORK_DIR))
                : Files.createTempDirectory(WORK_DIR);
        DocumentTranslationResult.Success translation;
        MarkdownDocument translated;
        try {
            translation = translate(state, before, workDir);
            translated = translator()
                    .readTranslation(translation.translatedDocument().path());
        } finally {
            if (!keepsWorkDir) {
                Files.deleteIfExists(workDir.resolve(SOURCE_FILE));
                Files.deleteIfExists(workDir.resolve(OUTPUT_FILE));
                Files.deleteIfExists(workDir);
            }
        }
        if (translation.usage() != null) {
            recordUsage(translation.usage());
        }
        for (var artifact : translation.artifacts().entrySet()) {
            state.writeArtifact(artifact.getKey(), artifact.getValue());
        }
        stats.set(translation.stats());
        var finish = state.target() == LanguageCode.VI && state.chineseSource() != null;
        // The gate runs on the raw translation: the finishing pass adds blocks and would skew the block ratio.
        var gate = QualityGateUtils.translate(
                before,
                translated,
                state.target(),
                translation.stats().failed(),
                translation.stats().warnings(),
                finish,
                state.gatePolicy());
        var details = new ArrayList<>(translation.details());
        var result = translated;
        if (finish) {
            var skippedFrom = state.skipped().size();
            result = TcmFormatPipelines.finishTarget(state.skipped(), state.chineseSource())
                    .run(translated);
            StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        }
        var file = state.write(step().outputName("md"), result);
        return new StepOutcome(gate, result, file, details);
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(translator().cacheKey(state.target(), state.glossary(), state.chineseSource()));
    }

    @Override
    public Optional<String> modelKey() {
        return translator().modelKey();
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        var current = stats.get();
        return current.failed() > 0 || !current.warnings().isEmpty()
                ? Optional.empty()
                : Optional.of(new StepSnapshot(current.translated(), List.of()));
    }

    @Override
    public StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        state.setSourceForCheck(state.document());
        stats.set(new TranslationStats(cached.successfulSections(), 0, 0, null, List.of()));
        var outcome = WorkflowStep.super.replay(state, cached);
        // the cost and the skill report belong to the run that filled the cache, not to this one
        var details = outcome.details().stream()
                .filter(line -> translator().runDetailPrefixes().stream().noneMatch(line::startsWith))
                .toList();
        return new StepOutcome(outcome.gate(), outcome.document(), outcome.output(), details);
    }

    private DocumentTranslationResult.Success translate(PipelineState state, MarkdownDocument document, Path workDir)
            throws IOException {
        var source = workDir.resolve(SOURCE_FILE);
        MarkdownDocumentUtils.writeDocument(document, source);
        var output = workDir.resolve(OUTPUT_FILE);
        // a file left by an earlier run must not pass for the result of this one
        Files.deleteIfExists(output);
        var request = new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(source), state.target(), null, state.glossary(), output);
        return switch (translationService.translateDocument(translator(), request)) {
            case DocumentTranslationResult.Success success -> success;
            case DocumentTranslationResult.Failure failure -> throw rethrow(failure);
        };
    }

    private IOException rethrow(DocumentTranslationResult.Failure failure) {
        // a run stopped by the turn limit or truncated has still been paid for
        if (failure.cause() instanceof ClaudeCliFailure cli) {
            recordUsage(ClaudeSkillTranslator.usageOf(cli.partialResult()));
        }
        if (failure.cause() instanceof RuntimeException e) {
            throw e;
        }
        return failure.cause() instanceof IOException e
                ? e
                : new IOException(failure.error().message(), failure.cause());
    }

    private void recordUsage(String spent) {
        usage.set(step().cliName() + " (Claude skill): " + spent);
    }
}
