package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import java.nio.file.Path;
import java.util.List;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;

public record StepOutcome(GateResult gate, MarkdownDocument document, Path output, List<String> details) {

    public StepOutcome {
        details = List.copyOf(details);
    }
}
