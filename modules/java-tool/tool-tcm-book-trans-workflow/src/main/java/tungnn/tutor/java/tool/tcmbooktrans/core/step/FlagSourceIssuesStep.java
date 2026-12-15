package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.check.SuspiciousTextUtils;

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
    public StepOutcome run(PipelineState state) {
        var found = SuspiciousTextUtils.tagged(SuspiciousTextUtils.scanSource(state.document()), state.current());
        state.suspects().addAll(found);
        return new StepOutcome(
                QualityGateUtils.scan(step(), found.size()), state.document(), null, List.of());
    }
}
