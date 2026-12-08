package tungnn.tutor.java.tool.doctrans.core.document;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.core.lib.multithread.ConcurrentUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOutputNameUtils;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.cache.NoOpTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.doctrans.core.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.text.BatchPolicy;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.text.TextTranslator;

public abstract class AbstractDocumentTranslator<D> implements DocumentTranslator {
    private static final Logger LOGGER = LoggerFactory.getLogger(AbstractDocumentTranslator.class);
    protected final TextTranslator textTranslator;
    protected final TranslationCache translationCache;
    private final BatchOverride batchOverride;

    protected AbstractDocumentTranslator(TextTranslator textTranslator) {
        this(textTranslator, NoOpTranslationCache.INSTANCE);
    }

    protected AbstractDocumentTranslator(TextTranslator textTranslator, TranslationCache translationCache) {
        this(textTranslator, translationCache, BatchOverride.NONE);
    }

    protected AbstractDocumentTranslator(
            TextTranslator textTranslator,
            TranslationCache translationCache,
            BatchOverride batchOverride) {
        this.batchOverride = Objects.requireNonNull(batchOverride, "batchOverride must not be null");
        this.textTranslator = Objects.requireNonNull(textTranslator, "textTranslator must not be null");
        this.translationCache = Objects.requireNonNull(translationCache, "translationCache must not be null");
    }

    private static boolean isApplicable(TextTranslationResult.Single result) {
        return result instanceof TextTranslationResult.Success(TextTranslationResult.TranslatedText translatedText)
                && translatedText != null
                && translatedText.translatedContent() != null;
    }

    private static boolean isMemorizable(TextTranslationResult.TranslatedText translatedText) {
        return !translatedText.translatedContent().isBlank();
    }

    private static boolean isBlank(String content) {
        return content == null || content.isBlank();
    }

    private static List<DocumentText.Block> flatten(List<DocumentText.Segment> segments) {
        return segments.stream().flatMap(segment -> segment.blocks().stream()).toList();
    }

    @Override
    public DocumentTranslationResult translate(DocumentTranslationRequest.Single request) {
        LOGGER.info(
                "Starting translation request for document path: {}, target language: {}",
                request.documentSource().path(),
                request.targetLanguage());
        D document = null;
        // The stage that fails decides which error code the caller gets.
        var errorCode = TranslationErrorCode.IO_ERROR;
        try {
            LOGGER.info("Opening document...");
            document = openDocument(request);
            LOGGER.info("Document opened successfully.");
            errorCode = TranslationErrorCode.UNKNOWN_ERROR;
            LOGGER.info("Collecting segments from document...");
            var segments = collectSegments(document);
            var textBlockCount = flatten(segments).size();
            LOGGER.info("Collected {} segments with {} text blocks", segments.size(), textBlockCount);
            LOGGER.info("Starting translation for {} text blocks...", textBlockCount);
            errorCode = TranslationErrorCode.TRANSLATION_FAILED;
            var translation = translateSegments(request, segments);
            LOGGER.info("Completed translation for {} text blocks.", translation.blocks().size());
            errorCode = TranslationErrorCode.UNKNOWN_ERROR;
            LOGGER.info("Applying translations to document blocks...");
            applyTranslation(translation.blocks());
            LOGGER.info("Translations applied successfully.");
            errorCode = TranslationErrorCode.IO_ERROR;
            var translationPath = buildTranslationPath(request);
            LOGGER.info("Saving translated document to path: {}", translationPath);
            saveDocument(translationPath, document);
            LOGGER.info("Document saved successfully.");
            return new DocumentTranslationResult.Success(
                    new DocumentTranslationResult.TranslatedDocument(translationPath), translation.stats());
        } catch (Exception e) {
            LOGGER.info(
                    "Failed to translate document: {}", request.documentSource().path(), e);
            return new DocumentTranslationResult.Failure(TranslationError.of(errorCode, e.getMessage()));
        } finally {
            if (document != null) {
                LOGGER.info("Closing document...");
                closeDocument(document);
                LOGGER.info("Document closed.");
            }
        }
    }

    protected abstract D openDocument(DocumentTranslationRequest.Single request);

    protected abstract List<DocumentText.Segment> collectSegments(D document);

    protected abstract void saveDocument(Path translationPath, D document);

    protected abstract BatchPolicy defaultBatchPolicy();

    protected final BatchPolicy batchPolicy() {
        return batchOverride.applyTo(defaultBatchPolicy());
    }

    private Translation translateSegments(
            DocumentTranslationRequest.Single request, List<DocumentText.Segment> segments) {
        var textBlocks = flatten(segments);
        if (textBlocks.isEmpty()) {
            LOGGER.debug("Text blocks list is empty, skipping translation.");
            return new Translation(List.of(), TranslationStats.NONE);
        }
        var targetLanguage = request.targetLanguage();
        Map<String, TextTranslationResult.TranslatedText> translatedTextByContent = new HashMap<>();
        // The first occurrence of a content decides which segment keeps its text unit.
        var seenContents = new HashSet<String>();
        var pendingBySegment = new ArrayList<List<TextTranslationRequest.TextUnit>>();
        int pendingCount = 0;
        int memoryHits = 0;
        for (var segment : segments) {
            var pendingUnits = new ArrayList<TextTranslationRequest.TextUnit>();
            for (var textBlock : segment.blocks()) {
                var content = textBlock.content();
                if (isBlank(content) || !seenContents.add(content)) {
                    continue;
                }
                var textUnitId = UUID.randomUUID().toString();
                var memorized = translationCache.find(targetLanguage, content);
                if (memorized.isPresent()) {
                    LOGGER.debug("Translation memory hit for text unit [id={}]", textUnitId);
                    memoryHits++;
                    translatedTextByContent.put(
                            content,
                            new TextTranslationResult.TranslatedText(
                                    textUnitId, content, memorized.get(), targetLanguage, true));
                } else {
                    LOGGER.debug("Translation memory miss for text unit [id={}]", textUnitId);
                    pendingUnits.add(new TextTranslationRequest.TextUnit(textUnitId, content));
                }
            }
            if (!pendingUnits.isEmpty()) {
                pendingBySegment.add(pendingUnits);
                pendingCount += pendingUnits.size();
            }
        }
        LOGGER.debug("Deduplicated {} text blocks into {} unique contents.", textBlocks.size(), seenContents.size());
        var batchPolicy = batchPolicy();
        var chunks = batchPolicy.chunkSegments(pendingBySegment);
        LOGGER.debug(
                "Split {} pending text units in {} segments into {} chunks [policy={}].",
                pendingCount,
                pendingBySegment.size(),
                chunks.size(),
                batchPolicy);
        var maxConcurrency = Math.max(1, textTranslator.maxConcurrency());
        var chunkTranslations = chunks.isEmpty()
                ? List.<List<TranslatedContent>>of()
                : ConcurrentUtils.executeConcurrently(
                        chunks, chunk -> translateChunk(request, chunk), maxConcurrency);
        int translated = 0;
        int failed = 0;
        String firstError = null;
        for (var chunkTranslation : chunkTranslations) {
            for (var translatedContent : chunkTranslation) {
                if (translatedContent.error() == null) {
                    translated++;
                } else {
                    failed++;
                    firstError = firstError != null ? firstError : translatedContent.error();
                }
                translatedTextByContent.put(translatedContent.content(), translatedContent.translatedText());
            }
        }
        var translatedTextBlocks = new ArrayList<TranslatedBlock>(textBlocks.size());
        for (var textBlock : textBlocks) {
            var translatedText = translatedTextByContent.get(textBlock.content());
            translatedTextBlocks.add(
                    translatedText != null
                            ? new TranslatedBlock(textBlock, translatedText)
                            : keepOriginalContent(textBlock, request.targetLanguage()));
        }
        return new Translation(
                translatedTextBlocks, new TranslationStats(translated, failed, memoryHits, firstError, List.of()));
    }

    private List<TranslatedContent> translateChunk(
            DocumentTranslationRequest.Single request, List<TextTranslationRequest.TextUnit> chunk) {
        var targetLanguage = request.targetLanguage();
        LOGGER.debug("Translating chunk of {} text units.", chunk.size());
        var batchRequest = new TextTranslationRequest.Batch(
                chunk, targetLanguage, request.translationContext(), request.translationGlossary());
        List<TextTranslationResult.Single> raw;
        try {
            raw = textTranslator.translateBatch(batchRequest).results();
        } catch (Exception e) {
            LOGGER.warn("Chunk translation threw, translating {} text units individually", chunk.size(), e);
            raw = translateUnitByUnit(batchRequest);
        }
        var aligned = TextTranslationResult.Batch.alignedTo(batchRequest, raw).results();
        var translatedContents = new ArrayList<TranslatedContent>(chunk.size());
        for (int i = 0; i < chunk.size(); i++) {
            translatedContents.add(toTranslatedContent(targetLanguage, chunk.get(i), aligned.get(i)));
        }
        return translatedContents;
    }

    private List<TextTranslationResult.Single> translateUnitByUnit(TextTranslationRequest.Batch batchRequest) {
        var results = new ArrayList<TextTranslationResult.Single>(
                batchRequest.textUnits().size());
        for (var textUnit : batchRequest.textUnits()) {
            try {
                results.add(textTranslator.translate(batchRequest.single(textUnit)));
            } catch (Exception e) {
                LOGGER.warn("Translation threw for text unit [id={}]", textUnit.id(), e);
                results.add(null);
            }
        }
        return results;
    }

    private TranslatedContent toTranslatedContent(
            LanguageCode targetLanguage,
            TextTranslationRequest.TextUnit textUnit,
            TextTranslationResult.Single result) {
        var content = textUnit.content();
        if (!isApplicable(result)) {
            LOGGER.debug(
                    "Translation failed or returned non-success for text unit [id={}], falling back to original"
                            + " content",
                    textUnit.id());
            return new TranslatedContent(content, null, errorOf(result));
        }
        var translatedText = ((TextTranslationResult.Success) result).translatedText();
        LOGGER.debug("Successfully translated text unit [id={}]", textUnit.id());
        if (isMemorizable(translatedText)) {
            translationCache.save(targetLanguage, content, translatedText.translatedContent());
        } else {
            LOGGER.debug("Skip saving blank translation to memory for text unit [id={}]", textUnit.id());
        }
        return new TranslatedContent(content, translatedText, null);
    }

    private static String errorOf(TextTranslationResult.Single result) {
        return result instanceof TextTranslationResult.Failure(TranslationError error) && error != null
                ? error.message()
                : "unknown error";
    }

    private TranslatedBlock keepOriginalContent(DocumentText.Block textBlock, LanguageCode targetLanguage) {
        return new TranslatedBlock(
                textBlock,
                new TextTranslationResult.TranslatedText(
                        UUID.randomUUID().toString(), textBlock.content(), textBlock.content(), targetLanguage));
    }

    private void applyTranslation(List<TranslatedBlock> translatedTextBlocks) {
        int count = 0;
        for (var item : translatedTextBlocks) {
            item.block().setContent(item.translatedText().translatedContent());
            count++;
        }
        LOGGER.debug("Applied translation to {} text blocks.", count);
    }

    private void closeDocument(D document) {
        if (document instanceof AutoCloseable autoCloseable) {
            try {
                autoCloseable.close();
                LOGGER.debug("AutoCloseable document closed successfully.");
            } catch (Exception e) {
                LOGGER.debug("Ignored exception while closing document", e);
            }
        }
    }

    protected Path buildTranslationPath(DocumentTranslationRequest.Single request) {
        var documentPath = request.documentSource().path();
        var fileNameNew = TranslationOutputNameUtils.translatedFileName(
                documentPath.getFileName().toString(), request.targetLanguage(), Instant.now());
        var parentDir = documentPath.getParent();
        var path = parentDir != null ? parentDir.resolve(fileNameNew) : Path.of(fileNameNew);
        LOGGER.debug("Built translation file path: {}", path);
        return path;
    }

    record TranslatedBlock(DocumentText.Block block, TextTranslationResult.TranslatedText translatedText) {}

    record TranslatedContent(String content, TextTranslationResult.TranslatedText translatedText, String error) {}

    private record Translation(List<TranslatedBlock> blocks, TranslationStats stats) {}
}
