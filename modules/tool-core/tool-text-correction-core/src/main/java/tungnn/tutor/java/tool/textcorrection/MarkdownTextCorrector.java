package tungnn.tutor.java.tool.textcorrection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.util.LlmOutputUtils;
import tungnn.tutor.java.core.lib.io.resource.ResourceUtils;
import tungnn.tutor.java.core.lib.multithread.ConcurrentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils.SourceBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownTransformUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

public class MarkdownTextCorrector {

    public static final int DEFAULT_CONCURRENCY = 5;

    private static final Logger LOGGER = LoggerFactory.getLogger(MarkdownTextCorrector.class);

    private final TextChat chat;
    private final String systemPrompt;
    private final int maxConcurrency;
    private final UnaryOperator<MarkdownDocument> preprocess;

    public MarkdownTextCorrector(TextChat chat, CorrectionProfile profile) {
        this(chat, profile, DEFAULT_CONCURRENCY);
    }

    public MarkdownTextCorrector(TextChat chat, CorrectionProfile profile, int maxConcurrency) {
        this(chat, profile, maxConcurrency, UnaryOperator.identity());
    }

    public MarkdownTextCorrector(
            TextChat chat, CorrectionProfile profile, int maxConcurrency, UnaryOperator<MarkdownDocument> preprocess) {
        this.chat = Objects.requireNonNull(chat, "chat must not be null");
        Objects.requireNonNull(profile, "profile must not be null");
        this.systemPrompt = ResourceUtils.getResourceAsString(profile.promptResource());
        this.maxConcurrency = Math.max(1, maxConcurrency);
        this.preprocess = Objects.requireNonNull(preprocess, "preprocess must not be null");
    }

    public CorrectionResult correct(MarkdownDocument source) {
        return correctBlocks(preprocess.apply(source).blocks());
    }

    public SourceCorrection correctSource(String markdown) {
        // only the corrected text is rewritten, so lists and spacing stay as written; nothing is preprocessed
        var located = MarkdownDocumentUtils.parseWithRanges(markdown);
        var result = correctBlocks(located.stream().map(SourceBlock::block).toList());
        var text = new StringBuilder(markdown);
        // back to front, so the offsets of the earlier blocks stay valid
        for (var fix : result.fixes().reversed()) {
            var target = located.get(fix.blockIndex());
            var replacement =
                    target.block() instanceof Heading ? fix.after().replaceAll("\\R+", " ") : fix.after();
            text.replace(target.start(), target.end(), replacement);
        }
        return new SourceCorrection(text.toString(), result);
    }

    private CorrectionResult correctBlocks(List<MarkdownBlock> blocks) {

        var groups = new LinkedHashMap<String, List<Integer>>();
        int textBlocks = 0;
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            if (isTextBlock(block) && !MarkdownTransformUtils.textOf(block).isBlank()) {
                groups.computeIfAbsent(MarkdownTransformUtils.textOf(block), k -> new ArrayList<>())
                        .add(i);
                textBlocks++;
            }
        }
        LOGGER.info(
                "Text correction: {} of {} blocks sent to the LLM as {} unique texts",
                textBlocks,
                blocks.size(),
                groups.size());

        var failures = new AtomicInteger();
        var firstError = new AtomicReference<String>();
        var texts = new ArrayList<>(groups.keySet());
        var fixedTexts = ConcurrentUtils.executeConcurrently(
                texts, text -> fixText(text, failures, firstError), maxConcurrency);

        var out = new ArrayList<MarkdownBlock>(blocks);
        var fixes = new ArrayList<CorrectionFix>();
        for (int k = 0; k < texts.size(); k++) {
            var fixed = fixedTexts.get(k);
            for (int i : groups.get(texts.get(k))) {
                var before = blocks.get(i);
                var after = withText(before, fixed);
                if (!after.equals(before)) {
                    out.set(i, after);
                    fixes.add(new CorrectionFix(i, MarkdownTransformUtils.textOf(before), fixed));
                }
            }
        }
        fixes.sort(Comparator.comparingInt(CorrectionFix::blockIndex));
        return new CorrectionResult(
                new MarkdownDocument(out), fixes, texts.size(), failures.get(), firstError.get());
    }

    private static boolean isTextBlock(MarkdownBlock block) {
        return block instanceof Heading || block instanceof Paragraph;
    }

    private static MarkdownBlock withText(MarkdownBlock block, String text) {
        return switch (block) {
            case Heading h -> new Heading(h.level(), text);
            default -> new Paragraph(text);
        };
    }

    private String fixText(String text, AtomicInteger failures, AtomicReference<String> firstError) {
        try {
            var fixed = LlmOutputUtils.clean(chat.chat(systemPrompt, text));
            // an empty answer would silently drop the block, so keep the original instead
            if (fixed.isBlank()) {
                recordFailure("the LLM returned an empty answer", failures, firstError);
                return text;
            }
            return fixed.strip();
        } catch (RuntimeException e) {
            recordFailure(String.valueOf(e.getMessage()), failures, firstError);
            return text;
        }
    }

    private static void recordFailure(String message, AtomicInteger failures, AtomicReference<String> firstError) {
        failures.incrementAndGet();
        firstError.compareAndSet(null, message);
        LOGGER.warn("Text correction failed for a block, keeping the original text: {}", message);
    }
}
