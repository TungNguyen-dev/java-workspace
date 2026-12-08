package tungnn.tutor.java.tool.doctrans.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.document.ingestion.TikaUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationContext;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.doctrans.core.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.document.DocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.document.impl.ExcelDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.document.impl.MarkdownDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.document.impl.SlideShowDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.document.impl.WordDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslation;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslationEngine;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslator;

public class DefaultTranslationService implements TranslationService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DefaultTranslationService.class);

    private final TextTranslator textTranslator;
    private final TranslationCache translationCache;
    private final Map<DocumentFormat, DocumentTranslator> documentTranslators;

    public DefaultTranslationService(
            TextTranslator textTranslator, TranslationCache translationCache, BatchOverride batchOverride) {
        this.textTranslator = Objects.requireNonNull(textTranslator, "textTranslator must not be null");
        this.translationCache = Objects.requireNonNull(translationCache, "translationCache must not be null");
        this.documentTranslators = Map.of(
                DocumentFormat.DOCX, new WordDocumentTranslator(textTranslator, translationCache, batchOverride),
                DocumentFormat.XLSX, new ExcelDocumentTranslator(textTranslator, translationCache, batchOverride),
                DocumentFormat.PPTX, new SlideShowDocumentTranslator(textTranslator, translationCache, batchOverride),
                DocumentFormat.MARKDOWN,
                        new MarkdownDocumentTranslator(textTranslator, translationCache, batchOverride));
    }

    @Override
    public TextTranslationResult.Single translateText(String text, LanguageCode target, TranslationContext context) {
        if (text == null || target == null) {
            return new TextTranslationResult.Failure(TranslationError.of(
                    TranslationErrorCode.INVALID_REQUEST, "Text and target language must not be null"));
        }
        var id = UUID.randomUUID().toString();
        var memorized = translationCache.find(target, text);
        if (memorized.isPresent()) {
            return new TextTranslationResult.Success(
                    new TextTranslationResult.TranslatedText(id, text, memorized.get(), target, true));
        }
        var result = textTranslator.translate(new TextTranslationRequest.Single(
                new TextTranslationRequest.TextUnit(id, text), target, context, null));
        if (result instanceof TextTranslationResult.Success(var translated)
                && translated.translatedContent() != null
                && !translated.translatedContent().isBlank()) {
            translationCache.save(target, text, translated.translatedContent());
        }
        return result;
    }

    @Override
    public DocumentTranslationResult translateDocument(Path document, LanguageCode target) {
        if (document == null || target == null) {
            return failure(TranslationErrorCode.INVALID_REQUEST, "Document and target language must not be null");
        }
        var format = formatOf(document);
        if (format.isEmpty()) {
            return failure(TranslationErrorCode.UNSUPPORTED_FORMAT, "Unsupported or unknown file format: " + document);
        }
        var request = new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(document), target, null, null);
        return documentTranslators.get(format.get()).translate(request);
    }

    @Override
    public MarkdownTranslation translateMarkdown(
            MarkdownTranslationEngine engine, MarkdownTranslationRequest request) throws IOException {
        Objects.requireNonNull(engine, "engine must not be null");
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(request.source(), "source must not be null");
        var start = System.currentTimeMillis();
        // Engine failures propagate unchanged: callers read engine specific data from them, such as the spent cost.
        var translation = engine.translate(request);
        LOGGER.debug(
                "Markdown translation to {} finished in {} ms",
                request.target(),
                System.currentTimeMillis() - start);
        return translation;
    }

    private static DocumentTranslationResult failure(TranslationErrorCode code, String message) {
        return new DocumentTranslationResult.Failure(TranslationError.of(code, message));
    }

    private static Optional<DocumentFormat> formatOf(Path document) {
        var byName = DocumentFormat.fromFileName(String.valueOf(document.getFileName()));
        if (byName.isPresent() || !Files.isRegularFile(document)) {
            return byName;
        }
        return TikaUtils.findExtensionByMediaType(TikaUtils.detectMediaType(document))
                .flatMap(DocumentFormat::fromExtension);
    }
}
