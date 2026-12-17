package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateUtils;

public final class ReadSourceStep implements WorkflowStep {

    private final Path source;

    public ReadSourceStep(Path source) {
        this.source = source;
    }

    @Override
    public StepId step() {
        return StepId.READ_SOURCE;
    }

    @Override
    public String description(PipelineState state) {
        return "Reading " + source.getFileName() + " as text";
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var doc = SourceMarkdownUtils.toMarkdown(source);
        var file = state.write(step().outputName("md"), doc);
        return new StepOutcome(
                QualityGateUtils.load(doc, state.needsChinese(), state.gatePolicy()),
                doc,
                file,
                List.of("Source: " + source.getFileName()));
    }
}
