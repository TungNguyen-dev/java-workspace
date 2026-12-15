package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateUtils;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;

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
        Path file;
        if (isMarkdown()) {
            var copy = IngestDocumentStep.copyOf(state.runDir(), source);
            file = Files.exists(copy) ? copy : source;
            state.use(doc, file);
            details.add("Already Markdown: not converted, using " + file.getFileName());
        } else {
            file = state.write(step().outputName("md"), doc);
        }
        boolean needsChinese = state.needsChinese();
        return new StepOutcome(
                QualityGateUtils.load(doc, needsChinese, state.gatePolicy()), doc, file, details);
    }

    private boolean isMarkdown() {
        var name = source.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".md") || name.endsWith(".markdown");
    }
}
