package tungnn.tutor.java.tool.doctrans.service;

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
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ExcelDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.MarkdownDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.SlideShowDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.WordDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslator;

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
        var memory = translationCache.forProfile(TranslationContext.profileName(context));
        var memorized = memory.find(target, text);
        if (memorized.isPresent()) {
            return new TextTranslationResult.Success(
                    new TextTranslationResult.TranslatedText(id, text, memorized.get(), target, true));
        }
        var result = textTranslator.translate(new TextTranslationRequest.Single(
                new TextTranslationRequest.TextUnit(id, text), target, context, null));
        if (result instanceof TextTranslationResult.Success(var translated)
                && translated.translatedContent() != null
                && !translated.translatedContent().isBlank()) {
            memory.save(target, text, translated.translatedContent());
        }
        return result;
    }

    @Override
    public DocumentTranslationResult translateDocument(Path document, LanguageCode target) {
        return translateDocument(document, target, (TranslationContext) null);
    }

    @Override
    public DocumentTranslationResult translateDocument(Path document, LanguageCode target, TranslationContext context) {
        if (document == null || target == null) {
            return failure(TranslationErrorCode.INVALID_REQUEST, "Document and target language must not be null");
        }
        var format = formatOf(document);
        if (format.isEmpty()) {
            return failure(TranslationErrorCode.UNSUPPORTED_FORMAT, "Unsupported or unknown file format: " + document);
        }
        var request = new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(document), target, context, null);
        return documentTranslators.get(format.get()).translate(request);
    }

    @Override
    public DocumentTranslationResult translateDocument(
            DocumentTranslator translator, DocumentTranslationRequest.Single request) {
        Objects.requireNonNull(translator, "translator must not be null");
        Objects.requireNonNull(request, "request must not be null");
        var start = System.currentTimeMillis();
        var result = translator.translate(request);
        LOGGER.debug(
                "Document translation to {} finished in {} ms",
                request.targetLanguage(),
                System.currentTimeMillis() - start);
        return result;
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
