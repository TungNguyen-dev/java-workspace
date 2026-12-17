package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.markdown.TcmFormatPipelines;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.util.StepDetailsUtils;

public final class LocalizeHeadingsStep implements WorkflowStep {

    @Override
    public Step step() {
        return Step.LOCALIZE_HEADINGS;
    }

    @Override
    public String description(PipelineState state) {
        return "Setting the Vietnamese section labels from the Chinese headings";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        if (state.target() != LanguageCode.VI) {
            return Optional.of(ONLY_VI);
        }
        if (!state.runs(Step.TRANSLATE)) {
            return Optional.of("no translation in this run");
        }
        return state.chineseSource() == null
                ? Optional.of("no structured Chinese source, rebuild-structure did not run")
                : Optional.empty();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        var skippedFrom = state.skipped().size();
        var localized = TcmFormatPipelines.localizeHeadings(state.skipped(), state.chineseSource())
                .run(before);
        var file = state.write(step().outputName("md"), localized);
        var details = new ArrayList<String>();
        StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        return new StepOutcome(QualityGateUtils.localizeHeadings(before, localized), localized, file, details);
    }
}
