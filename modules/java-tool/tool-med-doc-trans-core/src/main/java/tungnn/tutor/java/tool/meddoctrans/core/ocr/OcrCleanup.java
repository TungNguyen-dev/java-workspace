package tungnn.tutor.java.tool.meddoctrans.core.ocr;

import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownTransformUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.meddoctrans.core.markdown.MedMarkdownActions;
import tungnn.tutor.java.tool.meddoctrans.core.markdown.MedMarkdownRefiners;
import tungnn.tutor.java.tool.textcorrection.CorrectionProfile;
import tungnn.tutor.java.tool.textcorrection.CorrectionResult;
import tungnn.tutor.java.tool.textcorrection.MarkdownTextCorrector;

public class OcrCleanup {

    private final MarkdownTextCorrector corrector;

    public OcrCleanup(TextChat chat) {
        this(chat, MarkdownTextCorrector.DEFAULT_CONCURRENCY);
    }

    public OcrCleanup(TextChat chat, int maxConcurrency) {
        this.corrector =
                new MarkdownTextCorrector(chat, CorrectionProfile.ZH_OCR, maxConcurrency, OcrCleanup::normalize);
    }

    public CorrectionResult clean(MarkdownDocument source) {
        return corrector.correct(source);
    }

    private static MarkdownDocument normalize(MarkdownDocument source) {
        var normalized = MarkdownTransformUtils.normalize(MedMarkdownRefiners.forSource())
                .apply(source);
        var numbered = MarkdownTransformUtils.orderedListToParagraphs(true).apply(normalized);
        return MedMarkdownActions.listNumbersToEnumerationMark().apply(numbered);
    }
}
