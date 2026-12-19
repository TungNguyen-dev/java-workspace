package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.concurrent.atomic.AtomicReference;
import tungnn.tutor.java.ai.chat.model.ChatUsage;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.chat.session.ClaudeCliSessionChat;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.LlmMarkdownTranslator;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.TcmTranslator;
import tungnn.tutor.java.tool.doctrans.tcm.step.TranslateStep;

public final class TcmTranslators implements AutoCloseable {

    private final TcmTranslationRequest request;
    private final ClaudeEngineSettings settings;
    private final ClaudeCliSessionChat sessionChat;
    private final ChatUsage sessionUsage = new ChatUsage();
    private final AtomicReference<String> skillUsage = new AtomicReference<>();
    private final AtomicReference<TranslationStats> stats = new AtomicReference<>(TranslationStats.NONE);
    private final TranslationService translationService = TranslationService.withoutTextTranslator();

    private TcmTranslators(
            TcmTranslationRequest request, ClaudeEngineSettings settings, ClaudeCliSessionChat sessionChat) {
        this.request = request;
        this.settings = settings;
        this.sessionChat = sessionChat;
    }

    static TcmTranslators open(TcmTranslationRequest request, ClaudeEngineSettings settings) {
        // one session per document, closed when the document is done
        var sessionChat = request.usesClaudeSession()
                ? new ClaudeCliSessionChat(settings.sessionOptions().get())
                : null;
        return new TcmTranslators(request, settings, sessionChat);
    }

    public static boolean cachesLlmAnswers(TcmTranslationRequest request, StepId step) {
        return step.usesLlm()
                && !(step == StepId.TRANSLATE && (request.usesClaudeSkill() || request.usesClaudeSession()));
    }

    private static LlmMarkdownTranslator llmTranslator(StepChats chats) {
        return LlmMarkdownTranslator.of(chats.forStep(StepId.TRANSLATE));
    }

    TranslateStep translateStep(StepChats chats) {
        return new TranslateStep(translationService, () -> engine(chats), stats, skillUsage);
    }

    TranslationStats stats() {
        return stats.get();
    }

    String usageLine() {
        if (skillUsage.get() != null) {
            return skillUsage.get();
        }
        return sessionUsage.calls() == 0 ? null : sessionUsage.render(StepId.TRANSLATE.cliName() + " (Claude session)");
    }

    @Override
    public void close() {
        if (sessionChat != null) {
            sessionChat.close();
        }
    }

    private TcmTranslator engine(StepChats chats) {
        if (request.usesClaudeSkill()) {
            return settings.skillTranslator().get();
        }
        return sessionChat == null ? llmTranslator(chats) : sessionTranslator();
    }

    private LlmMarkdownTranslator sessionTranslator() {
        var engineKey = "claude-session|" + sessionChat.options().model() + "|"
                + sessionChat.options().effort();
        return LlmMarkdownTranslator.session(new MeteringChat(sessionChat, sessionUsage), engineKey);
    }
}
