package tungnn.tutor.java.tool.textcorrection;

import java.util.List;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

public record CorrectionResult(
        MarkdownDocument document, List<CorrectionFix> fixes, int checkedTexts, int failedTexts, String firstError) {}
