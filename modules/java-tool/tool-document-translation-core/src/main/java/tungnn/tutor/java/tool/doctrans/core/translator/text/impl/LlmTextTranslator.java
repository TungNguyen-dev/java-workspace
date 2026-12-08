package tungnn.tutor.java.tool.doctrans.core.translator.text.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.util.LlmOutputUtils;
import tungnn.tutor.java.core.lib.io.resource.ResourceUtils;
import tungnn.tutor.java.jackson.JsonMapperUtils;
import tungnn.tutor.java.tool.doctrans.core.translator.text.AbstractTextTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationResult;

public class LlmTextTranslator extends AbstractTextTranslator {

    private static final Logger LOGGER = LoggerFactory.getLogger(LlmTextTranslator.class);
    private static final JsonMapper OBJECT_MAPPER = JsonMapperUtils.createJsonMapper();
    private static final String SYSTEM_PROMPT_RESOURCE = "prompts/translate-text.md";
    private static final String BATCH_SYSTEM_PROMPT_RESOURCE = "prompts/translate-text-batch.md";

    public record Prompts(String single, String batch) {

        public Prompts {
            Objects.requireNonNull(single, "single must not be null");
            Objects.requireNonNull(batch, "batch must not be null");
        }

        public static Prompts defaults() {
            return new Prompts(
                    ResourceUtils.getResourceAsString(SYSTEM_PROMPT_RESOURCE),
                    ResourceUtils.getResourceAsString(BATCH_SYSTEM_PROMPT_RESOURCE));
        }

        public static Prompts load(Path instructionsDir, String inlineInstructions) {
            var parts = new ArrayList<String>();
            if (instructionsDir != null) {
                parts.addAll(readInstructionFiles(instructionsDir));
            }
            if (inlineInstructions != null && !inlineInstructions.isBlank()) {
                parts.add(inlineInstructions.strip());
            }
            return defaults().withInstructions(String.join("\n\n", parts));
        }

        public Prompts withInstructions(String instructions) {
            if (instructions == null || instructions.isBlank()) {
                return this;
            }
            var text = instructions.strip();
            LOGGER.info("Adding {} characters of instructions to the system prompts", text.length());
            var section = "\n\n# Additional instructions\n\n" + text;
            return new Prompts(single + section, batch + section);
        }

        private static List<String> readInstructionFiles(Path dir) {
            if (!Files.isDirectory(dir)) {
                throw new IllegalArgumentException("Prompt directory not found: " + dir.toAbsolutePath());
            }
            try (var entries = Files.list(dir)) {
                var contents = entries.filter(Prompts::isInstructionFile)
                        .sorted(Comparator.comparing(file -> file.getFileName().toString()))
                        .map(Prompts::read)
                        .filter(content -> !content.isBlank())
                        .toList();
                if (contents.isEmpty()) {
                    LOGGER.warn("No .md or .txt instructions found in prompt directory {}", dir.toAbsolutePath());
                }
                return contents;
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read prompt directory " + dir.toAbsolutePath(), e);
            }
        }

        private static boolean isInstructionFile(Path file) {
            var name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            return Files.isRegularFile(file)
                    && !name.startsWith(".")
                    && (name.endsWith(".md") || name.endsWith(".txt"));
        }

        private static String read(Path file) {
            try {
                return Files.readString(file).strip();
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read prompt file " + file.toAbsolutePath(), e);
            }
        }
    }

    private final LlmClient llmClient;
    private final int maxConcurrency;
    private final Prompts prompts;

    public LlmTextTranslator(LlmClient llmClient) {
        this(llmClient, defaultConcurrency(llmClient.provider()));
    }

    public LlmTextTranslator(LlmClient llmClient, int maxConcurrency) {
        this(llmClient, maxConcurrency, Prompts.defaults());
    }

    public LlmTextTranslator(LlmClient llmClient, int maxConcurrency, Prompts prompts) {
        this.prompts = Objects.requireNonNull(prompts, "prompts must not be null");
        this.llmClient = Objects.requireNonNull(llmClient, "llmClient must not be null");
        if (maxConcurrency < 1) {
            throw new IllegalArgumentException("maxConcurrency must be >= 1");
        }
        this.maxConcurrency = maxConcurrency;
        LOGGER.info(
                "LlmTextTranslator initialized [provider={}, maxConcurrency={}]", llmClient.provider(), maxConcurrency);
    }

    public static LlmTextTranslator create(LlmClient llmClient, Integer maxConcurrency) {
        return create(llmClient, maxConcurrency, Prompts.defaults());
    }

    public static LlmTextTranslator create(LlmClient llmClient, Integer maxConcurrency, Prompts prompts) {
        return new LlmTextTranslator(
                llmClient, maxConcurrency != null ? maxConcurrency : defaultConcurrency(llmClient.provider()), prompts);
    }

    static int defaultConcurrency(LlmProvider provider) {
        return switch (provider) {
            case OLLAMA, OLLAMA_OPENAI, LM_STUDIO, VLLM -> 1;
            case CLAUDE_CLI -> 2;
            case GOOGLE_GENAI, HUGGING_FACE, DEEPSEEK -> 10;
            default -> DEFAULT_MAX_CONCURRENCY;
        };
    }

    @Override
    protected List<TextTranslationResult.TranslatedText> doTranslateBatch(TextTranslationRequest.Batch request) {
        var sourceUnits = request.textUnits();
        var numberedUnits = new ArrayList<TextTranslationRequest.TextUnit>(sourceUnits.size());
        for (int i = 0; i < sourceUnits.size(); i++) {
            numberedUnits.add(new TextTranslationRequest.TextUnit(
                    String.valueOf(i + 1), sourceUnits.get(i).content()));
        }
        var numberedRequest = new TextTranslationRequest.Batch(
                numberedUnits, request.targetLanguage(), request.translationContext(), request.translationGlossary());
        var userPrompt = OBJECT_MAPPER.writeValueAsString(numberedRequest);
        LOGGER.trace("Batch User Prompt (JSON payload): {}", userPrompt);
        var raw = LlmOutputUtils.clean(llmClient.chat(prompts.batch(), userPrompt));
        BatchItem[] items;
        try {
            items = OBJECT_MAPPER.readValue(raw, BatchItem[].class);
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    "%s returned an unparsable batch translation".formatted(llmClient.provider()), e);
        }
        var translationByIndex = new HashMap<String, String>();
        for (var item : items) {
            if (item == null || item.id() == null || item.translation() == null) {
                continue;
            }
            if (translationByIndex.putIfAbsent(item.id().trim(), item.translation()) != null) {
                LOGGER.warn("Duplicate batch item id [{}] ignored", item.id());
            }
        }
        var translations = new ArrayList<TextTranslationResult.TranslatedText>(sourceUnits.size());
        for (int i = 0; i < sourceUnits.size(); i++) {
            var translation = translationByIndex.get(String.valueOf(i + 1));
            if (translation != null) {
                var textUnit = sourceUnits.get(i);
                translations.add(new TextTranslationResult.TranslatedText(
                        textUnit.id(), textUnit.content(), translation, request.targetLanguage()));
            }
        }
        return translations;
    }

    @Override
    public int maxConcurrency() {
        return maxConcurrency;
    }

    @Override
    protected TextTranslationResult.TranslatedText doTranslate(TextTranslationRequest.Single request) {
        var userPrompt = OBJECT_MAPPER.writeValueAsString(request);
        LOGGER.trace("User Prompt (JSON payload): {}", userPrompt);
        var translated = LlmOutputUtils.clean(llmClient.chat(prompts.single(), userPrompt));
        var textUnit = request.textUnit();
        var source = textUnit.content();
        if (translated.isEmpty() && source != null && !source.isBlank()) {
            throw new IllegalStateException("%s returned an empty translation for text unit [id=%s]"
                    .formatted(llmClient.provider(), textUnit.id()));
        }
        return new TextTranslationResult.TranslatedText(textUnit.id(), source, translated, request.targetLanguage());
    }

    record BatchItem(String id, String translation) {}
}
