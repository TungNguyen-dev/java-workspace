package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.util.DoseCheckUtils;
import tungnn.tutor.java.tool.tcmbooktrans.util.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;

public final class VerifyDosesStep implements WorkflowStep {

    @Override
    public Step step() {
        return Step.VERIFY_DOSES;
    }

    @Override
    public String description(PipelineState state) {
        return "Comparing the doses of the translation with the source";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        if (state.target() == LanguageCode.ZH) {
            return Optional.of("the target language is Chinese");
        }
        return state.sourceForCheck() == null
                ? Optional.of("no source text to compare with in this run")
                : Optional.empty();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        String rendered;
        int mismatches = 0;
        List<String> details;
        try {
            var result = DoseCheckUtils.compare(state.sourceForCheck(), state.document());
            state.setDoseCheck(result);
            mismatches = result.mismatches().size();
            rendered = DoseCheckUtils.render(result);
            details = List.of("Sections with different doses: " + mismatches);
        } catch (RuntimeException e) {
            // the check only informs the reader, so a failure must not stop the run
            var reason = ErrorUtils.describe(e);
            state.setDoseCheckError(reason);
            rendered = "Could not run: " + reason + "\n";
            details = List.of("Could not run: " + reason);
        }
        var file = state.writeArtifact(step().outputName("md"), rendered);
        return new StepOutcome(QualityGateUtils.verifyDoses(mismatches), state.document(), file, details);
    }
}
