package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.SuspiciousTextUtils;

public final class ScanTranslationStep implements WorkflowStep {

    @Override
    public StepId step() {
        return StepId.SCAN_TRANSLATION;
    }

    @Override
    public String description(PipelineState state) {
        return "Scanning the translation for suspicious text";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        var translated = state.runs(StepId.TRANSLATE)
                || state.runs(StepId.REFINE_TRANSLATION)
                || state.runs(StepId.FORMAT_FORMULAS);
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
