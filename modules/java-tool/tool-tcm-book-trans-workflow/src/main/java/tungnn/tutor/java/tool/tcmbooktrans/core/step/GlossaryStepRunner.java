package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.glossary.GlossarySource;

public final class GlossaryStepRunner implements StepRunner {

    private final GlossarySource source;
    private final String disabledReason;

    public GlossaryStepRunner(GlossarySource source) {
        this(source, null);
    }

    public GlossaryStepRunner(GlossarySource source, String disabledReason) {
        this.source = source;
        this.disabledReason = disabledReason;
    }

    @Override
    public Step step() {
        return Step.LOAD_GLOSSARY;
    }

    @Override
    public String description(PipelineState state) {
        return source == null ? "Loading the glossary" : "Loading the glossary from " + source.describe();
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        if (disabledReason != null) {
            return Optional.of(disabledReason);
        }
        if (!state.runs(Step.TRANSLATE_SEGMENTS)) {
            return Optional.of("the translate step is not selected");
        }
        if (state.target() == LanguageCode.ZH) {
            return Optional.of("the target language is Chinese");
        }
        return source == null ? Optional.of("no glossary source is configured") : Optional.empty();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var loaded = source.load();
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
