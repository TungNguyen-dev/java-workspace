package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;

public final class ConvertToMarkdownStep implements WorkflowStep {

    private final Path source;

    public ConvertToMarkdownStep(Path source) {
        this.source = source;
    }

    @Override
    public Step step() {
        return Step.CONVERT_TO_MARKDOWN;
    }

    @Override
    public String description(PipelineState state) {
        return "Loading " + source.getFileName() + " as Markdown";
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var doc = SourceMarkdownUtils.toMarkdown(source);
        var details = new ArrayList<String>();
        details.add("Source: " + source.getFileName());
        var file = state.write(step().outputName("md"), doc);
        boolean needsChinese = state.needsChinese();
        return new StepOutcome(QualityGateUtils.load(doc, needsChinese, state.gatePolicy()), doc, file, details);
    }
}
