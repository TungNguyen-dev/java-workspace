package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.concurrent.atomic.AtomicReference;
import tungnn.tutor.java.ai.advisor.usage.ChatUsage;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageAdvisor;
import tungnn.tutor.java.ai.chat.LlmClientChat;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.model.ClaudeCliSessionChatModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.LlmMarkdownTranslator;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.TcmTranslator;
import tungnn.tutor.java.tool.doctrans.tcm.step.TranslateStep;

public final class TcmTranslators implements AutoCloseable {

    private final TcmTranslationRequest request;
    private final ClaudeEngineSettings settings;
    private final ClaudeCliSessionChatModel sessionModel;
    private final ChatUsage sessionUsage = new ChatUsage();
    private final AtomicReference<String> skillUsage = new AtomicReference<>();
    private final AtomicReference<TranslationStats> stats = new AtomicReference<>(TranslationStats.NONE);
    private final TranslationService translationService = TranslationService.withoutTextTranslator();

    private TcmTranslators(
            TcmTranslationRequest request, ClaudeEngineSettings settings, ClaudeCliSessionChatModel sessionModel) {
        this.request = request;
        this.settings = settings;
        this.sessionModel = sessionModel;
    }

    static TcmTranslators open(TcmTranslationRequest request, ClaudeEngineSettings settings) {
        // one session per document, closed when the document is done
        var sessionModel = request.usesClaudeSession()
                ? new ClaudeCliSessionChatModel(settings.sessionOptions().get())
                : null;
        return new TcmTranslators(request, settings, sessionModel);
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
        if (sessionModel != null) {
            sessionModel.close();
        }
    }

    private TcmTranslator engine(StepChats chats) {
        if (request.usesClaudeSkill()) {
            return settings.skillTranslator().get();
        }
        return sessionModel == null ? llmTranslator(chats) : sessionTranslator();
    }

    private LlmMarkdownTranslator sessionTranslator() {
        var engineKey = "claude-session|" + sessionModel.options().model() + "|"
                + sessionModel.options().effort();
        var chat = new LlmClientChat(LlmClientUtils.of(sessionModel, LlmProvider.CLAUDE_CHAT))
                .withAdvisors(new ChatUsageAdvisor(sessionUsage));
        return LlmMarkdownTranslator.session(chat, engineKey);
    }
}
