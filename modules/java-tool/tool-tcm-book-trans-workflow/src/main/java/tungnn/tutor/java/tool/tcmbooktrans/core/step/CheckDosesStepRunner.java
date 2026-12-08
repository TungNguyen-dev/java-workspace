package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.check.DoseCheckUtils;

public final class CheckDosesStepRunner implements StepRunner {

    @Override
    public Step step() {
        return Step.CHECK_DOSES;
    }

    @Override
    public String description(PipelineState state) {
        return "Comparing doses and quantities with the source";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        if (state.sourceForCheck() == null) {
            return Optional.of("no source text to compare with in this run");
        }
        return state.target() == LanguageCode.ZH ? Optional.of("the target language is Chinese") : Optional.empty();
    }

    @Override
    public StepOutcome run(PipelineState state) {
        try {
            var result = DoseCheckUtils.compare(state.sourceForCheck(), state.document());
            var file = state.writeArtifact(step().outputName("md"), DoseCheckUtils.render(result));
            return new StepOutcome(
                    QualityGateUtils.checkDoses(result, state.gatePolicy()),
                    state.document(),
                    file,
                    List.of("Sections compared: " + result.sections()));
        } catch (IOException | RuntimeException e) {
            // Advisory step: a failure here must not stop the run before the export
            var reason = ErrorUtils.describe(e);
            return new StepOutcome(
                    QualityGateUtils.checkDosesUnavailable(reason), state.document(), null, List.of("Error: " + reason));
        }
    }
}
