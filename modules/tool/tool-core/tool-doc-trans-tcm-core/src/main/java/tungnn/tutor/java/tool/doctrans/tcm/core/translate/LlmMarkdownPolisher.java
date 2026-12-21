package tungnn.tutor.java.tool.doctrans.tcm.core.translate;

import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

public final class LlmMarkdownPolisher {

    private final LlmMarkdownTranslator engine;

    public LlmMarkdownPolisher(TextChat chat) {
        this(chat, LlmMarkdownTranslator.DEFAULT_CONCURRENCY);
    }

    public LlmMarkdownPolisher(TextChat chat, int maxConcurrency) {
        this.engine = LlmMarkdownTranslator.polishing(chat, maxConcurrency);
    }

    public static LlmMarkdownPolisher of(ConfiguredChat configured) {
        var polisher = configured.maxConcurrency() == null
                ? new LlmMarkdownPolisher(configured.chat())
                : new LlmMarkdownPolisher(configured.chat(), configured.maxConcurrency());
        polisher.engine.evictingWith(configured::evict);
        return polisher;
    }

    public MarkdownTranslation polish(MarkdownDocument source) {
        return engine.polish(source);
    }

    public String promptTemplate() {
        return engine.promptTemplate();
    }
}
