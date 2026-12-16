package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.util.SuspiciousTextUtils;

public final class FlagSourceIssuesStep implements WorkflowStep {

    @Override
    public Step step() {
        return Step.FLAG_SOURCE_ISSUES;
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
