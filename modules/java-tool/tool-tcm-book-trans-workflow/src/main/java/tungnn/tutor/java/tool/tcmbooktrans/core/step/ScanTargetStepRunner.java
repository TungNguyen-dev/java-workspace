package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.check.SuspiciousTextUtils;

public final class ScanTargetStepRunner implements StepRunner {

    @Override
    public Step step() {
        return Step.RUN_AUTO_QA;
    }

    @Override
    public String description(PipelineState state) {
        return "Scanning the translation for suspicious text";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        var translated =
                state.runs(Step.TRANSLATE_SEGMENTS) || state.runs(Step.REFINE_TRANSLATION) || state.runs(Step.FORMAT_TRANSLATION);
        return translated ? Optional.empty() : Optional.of("no translation in this run");
    }

    @Override
    public StepOutcome run(PipelineState state) {
        var found = SuspiciousTextUtils.tagged(
                SuspiciousTextUtils.scanTranslation(state.document(), state.target()), state.current());
        state.suspects().addAll(found);
        return new StepOutcome(
                QualityGateUtils.scan(step(), found.size()), state.document(), null, List.of());
    }
}
