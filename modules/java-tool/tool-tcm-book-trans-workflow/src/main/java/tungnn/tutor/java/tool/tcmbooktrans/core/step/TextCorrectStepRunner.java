package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import tungnn.tutor.java.core.lib.io.resource.ResourceUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.CachedStep;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.textcorrection.CorrectionProfile;
import tungnn.tutor.java.tool.textcorrection.CorrectionResult;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.ocr.OcrCleanup;

public final class TextCorrectStepRunner implements StepRunner {

    private final Supplier<OcrCleanup> cleanup;
    private CorrectionResult result;

    public TextCorrectStepRunner(Supplier<OcrCleanup> cleanup) {
        this.cleanup = cleanup;
    }

    @Override
    public Step step() {
        return Step.CLEAN_MARKDOWN;
    }

    @Override
    public String description(PipelineState state) {
        return "Correcting OCR and spelling errors in the source";
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        result = cleanup.get().clean(before);
        state.setFixes(result.fixes());
        var file = state.write(step().outputName("md"), result.document());
        return new StepOutcome(
                QualityGateUtils.textCorrect(before, state.document(), state.gatePolicy()),
                state.document(),
                file,
                List.of("Corrected blocks: " + result.fixes().size()));
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(ResourceUtils.getResourceAsString(CorrectionProfile.ZH_OCR.promptResource()));
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        return result.failedTexts() > 0 ? Optional.empty() : Optional.of(new StepSnapshot(0, result.fixes()));
    }

    @Override
    public StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        state.setFixes(cached.fixes());
        return StepRunner.super.replay(state, cached);
    }
}
