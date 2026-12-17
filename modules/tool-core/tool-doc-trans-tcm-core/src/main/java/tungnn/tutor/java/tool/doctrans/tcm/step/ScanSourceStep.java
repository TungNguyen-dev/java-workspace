package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.SuspiciousTextUtils;

public final class ScanSourceStep implements WorkflowStep {

    @Override
    public StepId step() {
        return StepId.SCAN_SOURCE;
    }

    @Override
    public String description(PipelineState state) {
        return "Scanning the Chinese source for suspicious text";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        return state.needsChinese() ? Optional.empty() : Optional.of("no Chinese source in this run");
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var file = state.write(step().outputName("md"), state.document());
        var found = SuspiciousTextUtils.tagged(SuspiciousTextUtils.scanSource(state.document()), state.current());
        state.suspects().addAll(found);
        return new StepOutcome(QualityGateUtils.scan(step(), found.size()), state.document(), file, List.of());
    }
}
