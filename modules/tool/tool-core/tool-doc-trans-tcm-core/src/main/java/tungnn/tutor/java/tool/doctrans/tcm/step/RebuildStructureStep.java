package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.markdown.FormatPipelineUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.doctrans.tcm.util.StepDetailsUtils;

public final class RebuildStructureStep implements WorkflowStep {

    @Override
    public StepId step() {
        return StepId.REBUILD_STRUCTURE;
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
        var refined = FormatPipelineUtils.rebuildStructure(state.skipped(), removedHan)
                .run(before);
        state.setChineseSource(refined);
        var file = state.write(step().outputName("md"), refined);
        var details = new ArrayList<String>();
        details.add("Han characters removed: " + removedHan.get());
        StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        return new StepOutcome(
                QualityGateUtils.rebuildStructure(before, refined, removedHan.get(), state.gatePolicy()),
                refined,
                file,
                details);
    }
}
