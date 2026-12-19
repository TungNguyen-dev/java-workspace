package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import tungnn.tutor.java.ai.advisor.cache.CacheKeyUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.cache.CachedStep;
import tungnn.tutor.java.tool.doctrans.tcm.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.LlmMarkdownPolisher;

public final class RefineTranslationStep implements WorkflowStep {

    private final Supplier<LlmMarkdownPolisher> polisherSource;

    private LlmMarkdownPolisher polisher;
    private TranslationStats stats = TranslationStats.NONE;

    public RefineTranslationStep(Supplier<LlmMarkdownPolisher> polisherSource) {
        this.polisherSource = polisherSource;
    }

    @Override
    public void prepare() {
        polisher();
    }

    private LlmMarkdownPolisher polisher() {
        // created on first use: a client can fail on a missing key, and an unselected step must not
        if (polisher == null) {
            polisher = polisherSource.get();
        }
        return polisher;
    }

    @Override
    public StepId step() {
        return StepId.REFINE_TRANSLATION;
    }

    @Override
    public String description(PipelineState state) {
        return "Polishing the Vietnamese text into a friendlier style";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        return state.target() == LanguageCode.VI ? Optional.empty() : Optional.of(ONLY_VI);
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        var polishing = polisher().polish(before);
        var polished = polishing.document();
        stats = polishing.stats();
        var file = state.write(step().outputName("md"), polished);
        return new StepOutcome(
                QualityGateUtils.polishTarget(
                        before, polished, state.target(), stats.failed(), stats.warnings(), state.gatePolicy()),
                polished,
                file,
                polishing.details());
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(
                CacheKeyUtils.sha256(polisher().promptTemplate(), state.target().name()));
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        return stats.failed() > 0 || !stats.warnings().isEmpty()
                ? Optional.empty()
                : Optional.of(new StepSnapshot(stats.translated(), List.of()));
    }

    @Override
    public StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        stats = new TranslationStats(cached.successfulSections(), 0, 0, null, List.of());
        return WorkflowStep.super.replay(state, cached);
    }
}
