package tungnn.tutor.java.tool.doctrans.service;

import java.io.IOException;
import java.nio.file.Path;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationContext;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.cache.NoOpTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.doctrans.core.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslation;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslationEngine;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslator;

public interface TranslationService {

    static TranslationService create(TextTranslator translator, TranslationCache cache, BatchOverride batchOverride) {
        return new DefaultTranslationService(translator, cache, batchOverride);
    }

    static TranslationService forMarkdown() {
        TextTranslator unavailable = request -> new TextTranslationResult.Failure(
                TranslationError.of(TranslationErrorCode.INVALID_REQUEST, "No text translator is configured"));
        return create(unavailable, NoOpTranslationCache.INSTANCE, BatchOverride.NONE);
    }

    TextTranslationResult.Single translateText(String text, LanguageCode target, TranslationContext context);

    DocumentTranslationResult translateDocument(Path document, LanguageCode target);

    MarkdownTranslation translateMarkdown(MarkdownTranslationEngine engine, MarkdownTranslationRequest request)
            throws IOException;
}
