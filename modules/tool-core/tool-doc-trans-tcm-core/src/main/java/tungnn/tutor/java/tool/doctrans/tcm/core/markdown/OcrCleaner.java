package tungnn.tutor.java.tool.doctrans.tcm.core.markdown;

import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownTransformUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.textcorrection.CorrectionProfile;
import tungnn.tutor.java.tool.textcorrection.CorrectionResult;
import tungnn.tutor.java.tool.textcorrection.MarkdownTextCorrector;

public class OcrCleaner {

    private final MarkdownTextCorrector corrector;

    public OcrCleaner(TextChat chat) {
        this(chat, MarkdownTextCorrector.DEFAULT_CONCURRENCY);
    }

    public OcrCleaner(TextChat chat, int maxConcurrency) {
        this.corrector =
                new MarkdownTextCorrector(chat, CorrectionProfile.ZH_OCR, maxConcurrency, OcrCleaner::normalize);
    }

    public static OcrCleaner of(ConfiguredChat configured) {
        return configured.maxConcurrency() == null
                ? new OcrCleaner(configured.chat())
                : new OcrCleaner(configured.chat(), configured.maxConcurrency());
    }

    private static MarkdownDocument normalize(MarkdownDocument source) {
        var normalized = MarkdownTransformUtils.normalize(MarkdownRefinerUtils.forSource())
                .apply(source);
        var numbered = MarkdownTransformUtils.orderedListToParagraphs(true).apply(normalized);
        return MarkdownActionUtils.listNumbersToEnumerationMark().apply(numbered);
    }

    public CorrectionResult clean(MarkdownDocument source) {
        return corrector.correct(source);
    }
}
