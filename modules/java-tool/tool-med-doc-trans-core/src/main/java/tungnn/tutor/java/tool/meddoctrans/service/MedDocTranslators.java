package tungnn.tutor.java.tool.meddoctrans.service;

import tungnn.tutor.java.tool.meddoctrans.core.translate.MedDocTranslator;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import tungnn.tutor.java.ai.chat.ChatUsage;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.client.ClaudeCliSessionChat;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.meddoctrans.core.Step;
import tungnn.tutor.java.tool.meddoctrans.core.glossary.GlossarySource;
import tungnn.tutor.java.tool.meddoctrans.core.step.GlossaryStepRunner;
import tungnn.tutor.java.tool.meddoctrans.core.step.StepRunner;
import tungnn.tutor.java.tool.meddoctrans.core.step.TranslateStepRunner;
import tungnn.tutor.java.tool.meddoctrans.core.translate.LlmMarkdownTranslator;
import tungnn.tutor.java.tool.meddoctrans.llm.StepChats;
import tungnn.tutor.java.tool.meddoctrans.service.report.MedDocReport;

final class MedDocTranslators implements AutoCloseable {

    record Rules(Set<Step> dropped, String skipReason) {}

    private final MedDocTranslationRequest request;
    private final ClaudeEngineSettings settings;
    private final ClaudeCliSessionChat sessionChat;
    private final ChatUsage sessionUsage = new ChatUsage();
    private final AtomicReference<String> skillUsage = new AtomicReference<>();
    private final AtomicReference<TranslationStats> stats = new AtomicReference<>(TranslationStats.NONE);
    private final TranslationService translationService = TranslationService.withoutTextTranslator();

    private MedDocTranslators(
            MedDocTranslationRequest request, ClaudeEngineSettings settings, ClaudeCliSessionChat sessionChat) {
        this.request = request;
        this.settings = settings;
        this.sessionChat = sessionChat;
    }

    static MedDocTranslators open(MedDocTranslationRequest request, ClaudeEngineSettings settings) {
        // one session per document, closed when the document is done
        var sessionChat = request.usesClaudeSession()
                ? new ClaudeCliSessionChat(settings.sessionOptions().get())
                : null;
        return new MedDocTranslators(request, settings, sessionChat);
    }

    static Rules rules(MedDocTranslationRequest request, StepChats chats) {
        var dropped = EnumSet.noneOf(Step.class);
        if (request.usesClaudeSkill()) {
            // the skill repairs the OCR errors and its translation needs no polishing
            dropped.add(Step.TEXT_CORRECT);
            dropped.add(Step.POLISH_TARGET);
        } else if (request.runs(Step.POLISH_TARGET)
                && (request.usesClaudeSession() || chats.usesClaude(Step.TRANSLATE))) {
            dropped.add(Step.POLISH_TARGET);
        }
        dropped.retainAll(request.steps());
        return new Rules(dropped, skipReason(request));
    }

    static String skipReason(MedDocTranslationRequest request) {
        return request.usesClaudeSkill()
                ? MedDocReport.CLAUDE_SKILL_SKIP
                : "skipped because the translation uses Claude";
    }

    static String skipLine(MedDocTranslationRequest request, Step step) {
        return request.usesClaudeSkill()
                ? step.cliName() + ": " + MedDocReport.CLAUDE_SKILL_SKIP
                : MedDocReport.CLAUDE_POLISH_SKIP;
    }

    static boolean cachesLlmAnswers(MedDocTranslationRequest request, Step step) {
        return step.usesLlm()
                && !(step == Step.TRANSLATE && (request.usesClaudeSkill() || request.usesClaudeSession()));
    }

    StepRunner glossaryRunner(GlossarySource source) {
        // the skill gets no glossary, so loading one would only mislead the report
        return request.usesClaudeSkill()
                ? new GlossaryStepRunner(null, "the translation uses the Claude skill")
                : new GlossaryStepRunner(source);
    }

    StepRunner translateRunner(StepChats chats) {
        return new TranslateStepRunner(translationService, engine(chats), stats, skillUsage);
    }

    TranslationStats stats() {
        return stats.get();
    }

    String usageLine() {
        if (skillUsage.get() != null) {
            return skillUsage.get();
        }
        return sessionUsage.calls() == 0 ? null : sessionUsage.render("translate (Claude session)");
    }

    @Override
    public void close() {
        if (sessionChat != null) {
            sessionChat.close();
        }
    }

    private MedDocTranslator engine(StepChats chats) {
        if (request.usesClaudeSkill()) {
            return settings.skillTranslator().get();
        }
        return sessionChat == null ? llmTranslator(chats) : sessionTranslator();
    }

    private static LlmMarkdownTranslator llmTranslator(StepChats chats) {
        var chat = chats.forStep(Step.TRANSLATE);
        return chat.maxConcurrency() == null
                ? new LlmMarkdownTranslator(chat.chat())
                : LlmMarkdownTranslator.of(chat.chat(), chat.maxConcurrency());
    }

    private LlmMarkdownTranslator sessionTranslator() {
        var engineKey = "claude-session|" + sessionChat.options().model() + "|"
                + sessionChat.options().effort();
        return LlmMarkdownTranslator.session(new MeteringChat(sessionChat, sessionUsage), engineKey);
    }
}
