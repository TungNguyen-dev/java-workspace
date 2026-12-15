package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.GlossarySourceUtils;

public final class LoadGlossaryStep implements WorkflowStep {

    private final GlossarySource userSource;

    public LoadGlossaryStep(GlossarySource userSource) {
        this.userSource = userSource;
    }

    @Override
    public Step step() {
        return Step.LOAD_GLOSSARY;
    }

    @Override
    public String description(PipelineState state) {
        var source = sourceFor(state);
        return source == null ? "Loading the glossary" : "Loading the glossary from " + source.describe();
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        if (state.claudeSkill()) {
            // the skill gets no glossary, so loading one would only mislead the report
            return Optional.of("the translation uses the Claude skill");
        }
        if (!state.runs(Step.TRANSLATE_SEGMENTS)) {
            return Optional.of("the translate step is not selected");
        }
        if (state.target() == LanguageCode.ZH) {
            return Optional.of("the target language is Chinese");
        }
        return sourceFor(state) == null ? Optional.of("no glossary source is configured") : Optional.empty();
    }

    private GlossarySource sourceFor(PipelineState state) {
        return GlossarySourceUtils.forTarget(state.target(), userSource);
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var loaded = sourceFor(state).load();
        state.setGlossary(loaded);
        var inDocument = loaded.restrictTo(state.document().toMarkdown());
        var file = state.writeArtifact(step().outputName("md"), inDocument.render());
        return new StepOutcome(
                QualityGateUtils.glossary(loaded.size(), inDocument.size()),
                state.document(),
                file,
                List.of("Entries: " + inDocument.size() + " of " + loaded.size() + " found in the document"));
    }
}
