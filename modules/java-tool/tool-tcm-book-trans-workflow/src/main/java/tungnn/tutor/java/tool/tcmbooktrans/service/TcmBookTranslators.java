package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.util.concurrent.atomic.AtomicReference;
import tungnn.tutor.java.ai.chat.ChatUsage;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.client.ClaudeCliSessionChat;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.LlmMarkdownTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.TcmBookTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.step.TranslateSegmentsStep;

public final class TcmBookTranslators implements AutoCloseable {

    private final TcmBookTranslationRequest request;
    private final ClaudeEngineSettings settings;
    private final ClaudeCliSessionChat sessionChat;
    private final ChatUsage sessionUsage = new ChatUsage();
    private final AtomicReference<String> skillUsage = new AtomicReference<>();
    private final AtomicReference<TranslationStats> stats = new AtomicReference<>(TranslationStats.NONE);
    private final TranslationService translationService = TranslationService.withoutTextTranslator();

    private TcmBookTranslators(
            TcmBookTranslationRequest request, ClaudeEngineSettings settings, ClaudeCliSessionChat sessionChat) {
        this.request = request;
        this.settings = settings;
        this.sessionChat = sessionChat;
    }

    static TcmBookTranslators open(TcmBookTranslationRequest request, ClaudeEngineSettings settings) {
        // one session per document, closed when the document is done
        var sessionChat = request.usesClaudeSession()
                ? new ClaudeCliSessionChat(settings.sessionOptions().get())
                : null;
        return new TcmBookTranslators(request, settings, sessionChat);
    }

    public static boolean cachesLlmAnswers(TcmBookTranslationRequest request, Step step) {
        return step.usesLlm()
                && !(step == Step.TRANSLATE_SEGMENTS && (request.usesClaudeSkill() || request.usesClaudeSession()));
    }

    TranslateSegmentsStep translateStep(StepChats chats) {
        return new TranslateSegmentsStep(translationService, () -> engine(chats), stats, skillUsage);
    }

    TranslationStats stats() {
        return stats.get();
    }

    String usageLine() {
        if (skillUsage.get() != null) {
            return skillUsage.get();
        }
        return sessionUsage.calls() == 0
                ? null
                : sessionUsage.render(Step.TRANSLATE_SEGMENTS.cliName() + " (Claude session)");
    }

    @Override
    public void close() {
        if (sessionChat != null) {
            sessionChat.close();
        }
    }

    private TcmBookTranslator engine(StepChats chats) {
        if (request.usesClaudeSkill()) {
            return settings.skillTranslator().get();
        }
        return sessionChat == null ? llmTranslator(chats) : sessionTranslator();
    }

    private static LlmMarkdownTranslator llmTranslator(StepChats chats) {
        return LlmMarkdownTranslator.of(chats.forStep(Step.TRANSLATE_SEGMENTS));
    }

    private LlmMarkdownTranslator sessionTranslator() {
        var engineKey = "claude-session|" + sessionChat.options().model() + "|"
                + sessionChat.options().effort();
        return LlmMarkdownTranslator.session(new MeteringChat(sessionChat, sessionUsage), engineKey);
    }
}
