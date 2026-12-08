package tungnn.tutor.java.tool.meddoc.core.translate;

import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.markdown.MarkdownTranslation;

public final class LlmMarkdownPolisher {

    private final LlmMarkdownTranslator engine;

    public LlmMarkdownPolisher(TextChat chat) {
        this(chat, LlmMarkdownTranslator.DEFAULT_CONCURRENCY);
    }

    public LlmMarkdownPolisher(TextChat chat, int maxConcurrency) {
        this.engine = LlmMarkdownTranslator.polishing(chat, maxConcurrency);
    }

    public MarkdownTranslation polish(MarkdownDocument source) {
        return engine.polish(source);
    }

    public String promptTemplate() {
        return engine.promptTemplate();
    }
}
