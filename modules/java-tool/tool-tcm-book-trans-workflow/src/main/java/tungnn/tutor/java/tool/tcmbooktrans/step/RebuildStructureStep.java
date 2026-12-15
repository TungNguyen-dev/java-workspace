package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.format.TcmFormatPipelines;
import tungnn.tutor.java.tool.tcmbooktrans.utils.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.utils.StepDetailsUtils;

public final class RebuildStructureStep implements WorkflowStep {

    @Override
    public Step step() {
        return Step.REBUILD_STRUCTURE;
    }

    @Override
    public String description(PipelineState state) {
        return "Structuring the source";
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        var removedHan = new AtomicInteger();
        var skippedFrom = state.skipped().size();
        var refined =
                TcmFormatPipelines.structureSource(state.skipped(), removedHan).run(before);
        state.setChineseSource(refined);
        var file = state.write(step().outputName("md"), refined);
        var details = new ArrayList<String>();
        details.add("Han characters removed: " + removedHan.get());
        StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        return new StepOutcome(
                QualityGateUtils.structureSource(before, refined, removedHan.get(), state.gatePolicy()),
                refined,
                file,
                details);
    }
}
