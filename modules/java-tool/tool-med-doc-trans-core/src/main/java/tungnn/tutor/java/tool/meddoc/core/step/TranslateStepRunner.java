package tungnn.tutor.java.tool.meddoc.core.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslation;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslationEngine;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslationRequest;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.cache.CachedStep;
import tungnn.tutor.java.tool.meddoc.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.meddoc.core.format.MedFormatPipelines;
import tungnn.tutor.java.tool.meddoc.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.meddoc.core.translate.ClaudeSkillTranslator;

public final class TranslateStepRunner implements StepRunner {

    private static final String WORK_DIR = "claude-skill";

    private final TranslationService translationService;
    private final MarkdownTranslationEngine engine;
    private final AtomicReference<TranslationStats> stats;
    private final AtomicReference<String> usage;

    public TranslateStepRunner(
            TranslationService translationService,
            MarkdownTranslationEngine engine,
            AtomicReference<TranslationStats> stats,
            AtomicReference<String> usage) {
        this.translationService = translationService;
        this.engine = engine;
        this.stats = stats;
        this.usage = usage;
    }

    @Override
    public Step step() {
        return Step.TRANSLATE;
    }

    @Override
    public String description(PipelineState state) {
        return "Translating to " + state.target().languageName() + engine.description();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        state.setSourceForCheck(before);
        MarkdownTranslation translation;
        try {
            translation = translationService.translateMarkdown(engine, requestOf(state));
        } catch (ClaudeCliFailure e) {
            // a run stopped by the turn limit or truncated has still been paid for
            recordUsage(ClaudeSkillTranslator.usageOf(e.partialResult()));
            throw e;
        }
        if (translation.usage() != null) {
            recordUsage(translation.usage());
        }
        for (var artifact : translation.artifacts().entrySet()) {
            state.writeArtifact(artifact.getKey(), artifact.getValue());
        }
        stats.set(translation.stats());
        var translated = translation.document();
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
        details.addAll(translation.runDetails());
        var result = translated;
        if (finish) {
            var skippedFrom = state.skipped().size();
            result = MedFormatPipelines.finishTarget(state.skipped(), state.chineseSource())
                    .run(translated);
            StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        }
        var file = state.write(step().outputName("md"), result);
        return new StepOutcome(gate, result, file, details);
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(engine.cacheKey(requestOf(state)));
    }

    @Override
    public Optional<String> modelKey() {
        return engine.modelKey();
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
        var outcome = StepRunner.super.replay(state, cached);
        // the cost and the skill report belong to the run that filled the cache, not to this one
        var details = outcome.details().stream()
                .filter(line -> engine.runDetailPrefixes().stream().noneMatch(line::startsWith))
                .toList();
        return new StepOutcome(outcome.gate(), outcome.document(), outcome.output(), details);
    }

    private MarkdownTranslationRequest requestOf(PipelineState state) {
        return new MarkdownTranslationRequest(
                state.document(),
                state.target(),
                null,
                state.glossary(),
                state.chineseSource(),
                state.runDir().resolve(WORK_DIR));
    }

    private void recordUsage(String spent) {
        usage.set(step().cliName() + " (Claude skill): " + spent);
    }
}
