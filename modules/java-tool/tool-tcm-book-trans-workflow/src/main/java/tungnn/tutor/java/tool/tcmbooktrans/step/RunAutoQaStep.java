package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.util.SuspiciousTextUtils;

public final class RunAutoQaStep implements WorkflowStep {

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
        var translated = state.runs(Step.TRANSLATE_SEGMENTS)
                || state.runs(Step.REFINE_TRANSLATION)
                || state.runs(Step.FORMAT_TRANSLATION);
        return translated ? Optional.empty() : Optional.of("no translation in this run");
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var file = state.write(step().outputName("md"), state.document());
        var found = SuspiciousTextUtils.tagged(
                SuspiciousTextUtils.scanTranslation(state.document(), state.target()), state.current());
        state.suspects().addAll(found);
        return new StepOutcome(QualityGateUtils.scan(step(), found.size()), state.document(), file, List.of());
    }
}
