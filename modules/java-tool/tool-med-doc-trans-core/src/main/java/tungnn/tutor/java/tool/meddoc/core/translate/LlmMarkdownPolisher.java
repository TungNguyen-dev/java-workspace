package tungnn.tutor.java.tool.meddoc.core.translate;

import java.util.List;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

public final class LlmMarkdownPolisher implements SectionStats {

    private final LlmMarkdownTranslator engine;

    public LlmMarkdownPolisher(TextChat chat) {
        this(chat, LlmMarkdownTranslator.DEFAULT_CONCURRENCY);
    }

    public LlmMarkdownPolisher(TextChat chat, int maxConcurrency) {
        this.engine = LlmMarkdownTranslator.polishing(chat, maxConcurrency);
    }

    public MarkdownDocument polish(MarkdownDocument source) {
        return engine.polish(source);
    }

    public String promptTemplate() {
        return engine.promptTemplate();
    }

    public void restoreSuccessCount(int count) {
        engine.restoreSuccessCount(count);
    }

    @Override
    public int successCount() {
        return engine.successCount();
    }

    @Override
    public int failureCount() {
        return engine.failureCount();
    }

    @Override
    public String firstError() {
        return engine.firstError();
    }

    @Override
    public List<String> warnings() {
        return engine.warnings();
    }
}
