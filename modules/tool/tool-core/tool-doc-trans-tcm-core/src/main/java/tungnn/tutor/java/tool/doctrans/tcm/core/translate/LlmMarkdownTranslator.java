package tungnn.tutor.java.tool.doctrans.tcm.core.translate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.advisor.cache.CacheKeyUtils;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmOutputUtils;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.foundation.io.resource.ResourceUtils;
import tungnn.tutor.java.foundation.multithread.ConcurrentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownTransformUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.tcm.core.markdown.MarkdownActionUtils;
import tungnn.tutor.java.tool.doctrans.tcm.util.ErrorUtils;
import tungnn.tutor.java.tool.doctrans.tcm.util.SectionDetailsUtils;

public final class LlmMarkdownTranslator implements TcmTranslator {

    public static final int DEFAULT_CONCURRENCY = 5;
    public static final int DEFAULT_MAX_CHUNK_CHARS = 4000;
    public static final int DEFAULT_MAX_PRESCRIPTION_CHARS = 15000;

    private static final Logger LOGGER = LoggerFactory.getLogger(LlmMarkdownTranslator.class);
    private static final String PROMPT_RESOURCE = "prompts/translate-tcm-text.md";
    private static final String POLISH_PROMPT_RESOURCE = "prompts/polish-vietnamese.md";
    private static final String LANGUAGE_PLACEHOLDER = "{targetLanguage}";
    private static final String LANGUAGE_RULES_PLACEHOLDER = "{languageRules}";
    private static final String LANGUAGE_RULES_PREFIX = "prompts/translate-tcm-text.";
    private static final String SESSION_INSTRUCTION = """

        Translate only the section below. Reply with its translation only, without any introduction, and do not \
        refer to earlier sections.

        """;
    private static final int MAX_SECTION_LEVEL = 3;
    private static final int PRESCRIPTION_LEVEL = 3;

    private final TextChat chat;
    private final String promptTemplate;
    private final int maxConcurrency;
    private final int maxChunkChars;
    private final int maxPrescriptionChars;
    private final boolean session;
    private final String engineKey;
    private BiConsumer<String, String> evictor = (system, user) -> {};

    public LlmMarkdownTranslator(TextChat chat) {
        this(chat, DEFAULT_CONCURRENCY, DEFAULT_MAX_CHUNK_CHARS);
    }

    public LlmMarkdownTranslator(TextChat chat, int maxConcurrency, int maxChunkChars) {
        this(chat, maxConcurrency, maxChunkChars, DEFAULT_MAX_PRESCRIPTION_CHARS);
    }

    public LlmMarkdownTranslator(TextChat chat, int maxConcurrency, int maxChunkChars, int maxPrescriptionChars) {
        this(chat, PROMPT_RESOURCE, maxConcurrency, maxChunkChars, maxPrescriptionChars, false, null);
    }

    private LlmMarkdownTranslator(
            TextChat chat,
            String promptResource,
            int maxConcurrency,
            int maxChunkChars,
            int maxPrescriptionChars,
            boolean session,
            String engineKey) {
        this.session = session;
        this.engineKey = engineKey;
        this.chat = Objects.requireNonNull(chat, "chat must not be null");
        this.promptTemplate = ResourceUtils.getResourceAsString(promptResource);
        this.maxConcurrency = Math.max(1, maxConcurrency);
        this.maxChunkChars = Math.max(1, maxChunkChars);
        this.maxPrescriptionChars = Math.max(1, maxPrescriptionChars);
    }

    public static LlmMarkdownTranslator of(ConfiguredChat configured) {
        return (configured.maxConcurrency() == null
                        ? new LlmMarkdownTranslator(configured.chat())
                        : of(configured.chat(), configured.maxConcurrency()))
                .evictingWith(configured::evict);
    }

    LlmMarkdownTranslator evictingWith(BiConsumer<String, String> evictor) {
        this.evictor = evictor;
        return this;
    }

    public static LlmMarkdownTranslator of(TextChat chat, int maxConcurrency) {
        return new LlmMarkdownTranslator(chat, maxConcurrency, DEFAULT_MAX_CHUNK_CHARS);
    }

    public static LlmMarkdownTranslator session(TextChat chat) {
        return session(chat, null);
    }

    public static LlmMarkdownTranslator session(TextChat chat, String engineKey) {
        return new LlmMarkdownTranslator(
                chat, PROMPT_RESOURCE, 1, DEFAULT_MAX_CHUNK_CHARS, DEFAULT_MAX_PRESCRIPTION_CHARS, true, engineKey);
    }

    static LlmMarkdownTranslator polishing(TextChat chat, int maxConcurrency) {
        return new LlmMarkdownTranslator(
                chat,
                POLISH_PROMPT_RESOURCE,
                maxConcurrency,
                DEFAULT_MAX_CHUNK_CHARS,
                DEFAULT_MAX_PRESCRIPTION_CHARS,
                false,
                null);
    }

    private static String languageRules(LanguageCode target) {
        var resource = LANGUAGE_RULES_PREFIX + target.name().toLowerCase(Locale.ROOT) + ".md";
        try (var in = ResourceUtils.getResourceAsStream(resource)) {
            return in == null ? "" : ResourceUtils.getResourceAsString(resource);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Integer> headingLevels(List<MarkdownBlock> blocks) {
        return blocks.stream()
                .filter(Heading.class::isInstance)
                .map(b -> ((Heading) b).level())
                .toList();
    }

    private static boolean isPrescription(List<MarkdownBlock> section) {
        return section.get(0) instanceof Heading h && h.level() == PRESCRIPTION_LEVEL;
    }

    private static int sizeOf(List<MarkdownBlock> blocks) {
        return blocks.stream().mapToInt(b -> b.toMarkdown().length()).sum();
    }

    private static String titleOf(List<MarkdownBlock> section) {
        var first = section.get(0);
        var text = first instanceof Heading h ? h.text() : first instanceof Paragraph(String text1) ? text1 : "";
        var title = text.strip().replaceAll("\\s+", " ");
        return title.length() <= 30 ? title : title.substring(0, 30) + "…";
    }

    @Override
    public DocumentTranslationResult translate(DocumentTranslationRequest.Single request) {
        try {
            var source = MarkdownDocumentUtils.readDocumentWithoutLists(
                    request.documentSource().path());
            var translation = translate(source, request.targetLanguage(), request.translationGlossary());
            var output = request.resolveOutputPath(Instant.now());
            MarkdownDocumentUtils.writeDocument(translation.document(), output);
            var details = new ArrayList<>(translation.details());
            details.addAll(translation.runDetails());
            return new DocumentTranslationResult.Success(
                    new DocumentTranslationResult.TranslatedDocument(output),
                    translation.stats(),
                    details,
                    translation.artifacts(),
                    translation.usage());
        } catch (Exception e) {
            return new DocumentTranslationResult.Failure(
                    TranslationError.of(TranslationErrorCode.TRANSLATION_FAILED, e.getMessage()), e);
        }
    }

    public MarkdownTranslation translate(MarkdownDocument source, LanguageCode target) {
        return translate(source, target, null);
    }

    public MarkdownTranslation translate(MarkdownDocument source, LanguageCode target, Glossary glossary) {
        return process(source, translationPrompt(target), "Translating", glossary);
    }

    MarkdownTranslation polish(MarkdownDocument source) {
        return process(source, promptTemplate, "Polishing", null);
    }

    private MarkdownTranslation process(MarkdownDocument source, String prompt, String action, Glossary glossary) {
        var tally = new Tally();
        var chunks = chunk(source.blocks());
        LOGGER.info("{} {} blocks in {} sections", action, source.blocks().size(), chunks.size());

        List<List<MarkdownBlock>> translated;
        if (session) {
            // every section is a turn of one conversation, so they must be sent one by one and in order
            translated = new ArrayList<>();
            for (var c : chunks) {
                translated.add(translateChunk(c, prompt, glossary, tally));
            }
        } else {
            translated = ConcurrentUtils.executeConcurrently(
                    chunks, c -> translateChunk(c, prompt, glossary, tally), maxConcurrency);
        }

        var blocks = new ArrayList<MarkdownBlock>();
        translated.forEach(blocks::addAll);
        var document = new MarkdownDocument(blocks);
        // The LLM may answer "1. text" as a list; keep every list number as a plain "N. text"
        // paragraph.
        document = MarkdownTransformUtils.orderedListToParagraphs(true).apply(document);
        var stats = tally.stats();
        return new MarkdownTranslation(
                MarkdownActionUtils.enumerationMarkToListNumber().apply(document),
                stats,
                SectionDetailsUtils.describe(stats),
                List.of(),
                Map.of(),
                null);
    }

    public String promptTemplate() {
        return promptTemplate;
    }

    public String translationPrompt(LanguageCode target) {
        return promptTemplate
                .replace(LANGUAGE_RULES_PLACEHOLDER, languageRules(target))
                .replace(LANGUAGE_PLACEHOLDER, target.languageName());
    }

    @Override
    public String cacheKey(LanguageCode target, Glossary glossary, MarkdownDocument chineseSource) {
        // The finishing pass reads the Chinese source and the prompt carries the glossary, so both are
        // inputs
        var inputs = new ArrayList<String>(List.of(translationPrompt(target), target.name(), String.valueOf(glossary)));
        inputs.add(chineseSource == null ? null : chineseSource.toMarkdown());
        // another engine or model gives another translation, the LLM engine keeps its existing keys
        if (engineKey != null) {
            inputs.add(engineKey);
        }
        return CacheKeyUtils.sha256(inputs.toArray(String[]::new));
    }

    private List<MarkdownBlock> translateChunk(Chunk chunk, String prompt, Glossary glossary, Tally tally) {
        var text = chunk.blocks().stream().map(MarkdownBlock::toMarkdown).collect(Collectors.joining("\n"));
        if (text.isBlank()) {
            return chunk.blocks();
        }
        String systemPrompt = null;
        try {
            var glossarySection = glossary == null ? "" : glossary.promptSectionFor(text);
            if (!glossarySection.isEmpty() && LOGGER.isDebugEnabled()) {
                LOGGER.debug(
                        "Section {} ({}): {} glossary entries attached",
                        chunk.index(),
                        chunk.title(),
                        glossary.matching(text).size());
            }
            // the session records its system prompt on the first turn, so the glossary travels in the
            // user message
            systemPrompt = session ? prompt : prompt + glossarySection;
            var userMessage = session ? glossarySection + SESSION_INSTRUCTION + text : text;
            var answer = LlmOutputUtils.clean(chat.chat(systemPrompt, userMessage));
            var blocks = answer == null || answer.isBlank()
                    ? List.<MarkdownBlock>of()
                    : MarkdownDocumentUtils.parse(answer).blocks();
            if (blocks.isEmpty()) {
                evict(systemPrompt, text);
                recordFailure(chunk, "the LLM returned an empty translation", tally);
                return chunk.blocks();
            }
            if (!checkHeadings(chunk, blocks, tally)) {
                evict(systemPrompt, text);
            }
            tally.success.incrementAndGet();
            return blocks;
        } catch (RuntimeException e) {
            evict(systemPrompt, text);
            recordFailure(chunk, ErrorUtils.describe(e), tally);
            return chunk.blocks();
        }
    }

    private void evict(String systemPrompt, String text) {
        // a rejected answer must not be replayed from the cache on the next run
        if (systemPrompt != null) {
            evictor.accept(systemPrompt, text);
        }
    }

    private boolean checkHeadings(Chunk chunk, List<MarkdownBlock> translated, Tally tally) {
        var before = headingLevels(chunk.blocks());
        var after = headingLevels(translated);
        if (before.equals(after)) {
            return true;
        }
        tally.warnings.add("section %d (%s): heading levels changed from %s to %s"
                .formatted(chunk.index(), chunk.title(), before, after));
        return false;
    }

    private void recordFailure(Chunk chunk, String message, Tally tally) {
        LOGGER.warn(
                "Translation of section {} ({}) failed, keeping the original: {}",
                chunk.index(),
                chunk.title(),
                message);
        tally.failure.incrementAndGet();
        tally.firstError.compareAndSet(
                null,
                "section %d (%s): %s"
                        .formatted(chunk.index(), chunk.title(), message == null ? "unknown error" : message));
    }

    private List<Chunk> chunk(List<MarkdownBlock> blocks) {
        var sections = new ArrayList<List<MarkdownBlock>>();
        var current = new ArrayList<MarkdownBlock>();
        for (var block : blocks) {
            if (block instanceof Heading h && h.level() <= MAX_SECTION_LEVEL && !current.isEmpty()) {
                sections.add(current);
                current = new ArrayList<>();
            }
            current.add(block);
        }
        if (!current.isEmpty()) {
            sections.add(current);
        }

        var chunks = new ArrayList<Chunk>();
        for (var section : sections) {
            var title = titleOf(section);
            var parts = isPrescription(section) ? splitPrescription(section, title) : splitByBlocks(section);
            for (var part : parts) {
                chunks.add(new Chunk(chunks.size() + 1, title, part));
            }
        }
        return chunks;
    }

    private List<List<MarkdownBlock>> splitByBlocks(List<MarkdownBlock> section) {
        var parts = new ArrayList<List<MarkdownBlock>>();
        var part = new ArrayList<MarkdownBlock>();
        int size = 0;
        for (var block : section) {
            int blockSize = block.toMarkdown().length();
            if (!part.isEmpty() && size + blockSize > maxChunkChars) {
                parts.add(part);
                part = new ArrayList<>();
                size = 0;
            }
            part.add(block);
            size += blockSize;
        }
        if (!part.isEmpty()) {
            parts.add(part);
        }
        return parts;
    }

    private List<List<MarkdownBlock>> splitPrescription(List<MarkdownBlock> section, String title) {
        int total = sizeOf(section);
        if (total <= maxPrescriptionChars) {
            return List.of(section);
        }

        // The prescription heading and any lead text stay with the first sub-section.
        var subSections = new ArrayList<List<MarkdownBlock>>();
        var current = new ArrayList<MarkdownBlock>();
        boolean seenSubHeading = false;
        for (var block : section) {
            if (block instanceof Heading h && h.level() == PRESCRIPTION_LEVEL + 1) {
                if (seenSubHeading) {
                    subSections.add(current);
                    current = new ArrayList<>();
                }
                seenSubHeading = true;
            }
            current.add(block);
        }
        subSections.add(current);

        var parts = new ArrayList<List<MarkdownBlock>>();
        var part = new ArrayList<MarkdownBlock>();
        int size = 0;
        for (var subSection : subSections) {
            int subSize = sizeOf(subSection);
            if (!part.isEmpty() && size + subSize > maxPrescriptionChars) {
                parts.add(part);
                part = new ArrayList<>();
                size = 0;
            }
            part.addAll(subSection);
            size += subSize;
        }
        if (!part.isEmpty()) {
            parts.add(part);
        }
        LOGGER.warn(
                "Prescription {} ({} chars) exceeds {} chars, split into {} parts at sub-headings",
                title,
                total,
                maxPrescriptionChars,
                parts.size());
        return parts;
    }

    private record Chunk(int index, String title, List<MarkdownBlock> blocks) {}

    private static final class Tally {
        private final AtomicInteger success = new AtomicInteger();
        private final AtomicInteger failure = new AtomicInteger();
        private final AtomicReference<String> firstError = new AtomicReference<>();
        private final List<String> warnings = new CopyOnWriteArrayList<>();

        private TranslationStats stats() {
            return new TranslationStats(success.get(), failure.get(), 0, firstError.get(), warnings);
        }
    }
}
