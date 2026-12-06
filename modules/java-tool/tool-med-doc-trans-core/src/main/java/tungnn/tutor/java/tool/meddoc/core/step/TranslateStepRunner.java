package tungnn.tutor.java.tool.meddoc.core.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.tool.meddoc.core.cache.CachedStep;
import tungnn.tutor.java.tool.meddoc.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.meddoc.core.format.MedFormatPipelines;
import tungnn.tutor.java.tool.meddoc.core.translate.LlmMarkdownTranslator;

public final class TranslateStepRunner implements StepRunner {

    private final LlmMarkdownTranslator translator;
    private final String engineKey;

    public TranslateStepRunner(LlmMarkdownTranslator translator) {
        this(translator, null);
    }

    public TranslateStepRunner(LlmMarkdownTranslator translator, String engineKey) {
        this.translator = translator;
        this.engineKey = engineKey;
    }

    @Override
    public Step step() {
        return Step.TRANSLATE;
    }

    @Override
    public String description(PipelineState state) {
        return "Translating to " + state.target().languageName();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        state.setSourceForCheck(before);
        var translated = translator.translate(before, state.target(), state.glossary());
        var finish = state.target() == LanguageCode.VI && state.chineseSource() != null;
        // The gate runs on the raw translation: the finishing pass adds blocks and would skew the block ratio.
        var gate = QualityGateUtils.translate(
                before,
                translated,
                state.target(),
                translator.failureCount(),
                translator.warnings(),
                finish,
                state.gatePolicy());
        var details = new ArrayList<>(StepDetailsUtils.sections(translator));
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
        var source = state.chineseSource();
        // The finishing pass reads the Chinese source and the prompt carries the glossary, so both are inputs
        var inputs = new ArrayList<String>(List.of(
                translator.translationPrompt(state.target()),
                state.target().name(),
                String.valueOf(state.glossary())));
        inputs.add(source == null ? null : source.toMarkdown());
        // another engine or model gives another translation, the LLM engine keeps its existing keys
        if (engineKey != null) {
            inputs.add(engineKey);
        }
        return Optional.of(CacheKeyUtils.sha256(inputs.toArray(String[]::new)));
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        return translator.failureCount() > 0 || !translator.warnings().isEmpty()
                ? Optional.empty()
                : Optional.of(new StepSnapshot(translator.successCount(), List.of()));
    }

    @Override
    public StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        state.setSourceForCheck(state.document());
        translator.restoreSuccessCount(cached.successfulSections());
        return StepRunner.super.replay(state, cached);
    }
}
