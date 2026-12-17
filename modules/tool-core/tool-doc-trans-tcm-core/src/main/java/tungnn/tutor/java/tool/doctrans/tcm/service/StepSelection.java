package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.service.pipeline.StepRecorder;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.TcmRunReport;

record StepSelection(Set<StepId> running, Map<StepId, String> dropped, List<String> skipLines) {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepSelection.class);

    static StepSelection of(TcmTranslationRequest request, StepChats chats) {
        var dropped = droppedBy(request, chats);
        if (dropped.isEmpty()) {
            return new StepSelection(request.steps(), Map.of(), List.of());
        }
        var reason = reasonFor(request);
        var running = EnumSet.copyOf(request.steps());
        running.removeAll(dropped);
        if (running.isEmpty()) {
            throw new IllegalArgumentException(
                    "The " + names(dropped) + " step is " + reason + ", nothing is left to run");
        }
        var reasons = new EnumMap<StepId, String>(StepId.class);
        var lines = new ArrayList<String>();
        for (var step : dropped) {
            LOGGER.warn("[{}] Skipped: {}", step.cliName(), reason);
            reasons.put(step, reason);
            lines.add(skipLine(request, step));
        }
        return new StepSelection(running, reasons, lines);
    }

    private static Set<StepId> droppedBy(TcmTranslationRequest request, StepChats chats) {
        var dropped = EnumSet.noneOf(StepId.class);
        if (request.usesClaudeSkill()) {
            // the skill repairs the OCR errors and its translation needs no polishing
            dropped.add(StepId.CORRECT_TEXT);
            dropped.add(StepId.REFINE_TRANSLATION);
        } else if (request.runs(StepId.REFINE_TRANSLATION)
                && (request.usesClaudeSession() || chats.usesClaude(StepId.TRANSLATE))) {
            dropped.add(StepId.REFINE_TRANSLATION);
        }
        dropped.retainAll(request.steps());
        return dropped;
    }

    private static String reasonFor(TcmTranslationRequest request) {
        return request.usesClaudeSkill()
                ? TcmRunReport.CLAUDE_SKILL_SKIP
                : "skipped because the translation uses Claude";
    }

    private static String skipLine(TcmTranslationRequest request, StepId step) {
        return request.usesClaudeSkill()
                ? step.cliName() + ": " + TcmRunReport.CLAUDE_SKILL_SKIP
                : TcmRunReport.CLAUDE_POLISH_SKIP;
    }

    private static String names(Set<StepId> steps) {
        return steps.stream().map(StepId::cliName).collect(Collectors.joining(" and "));
    }

    TcmTranslationRequest applyTo(TcmTranslationRequest request) {
        return dropped.isEmpty() ? request : request.withSteps(running);
    }

    void recordSkips(StepRecorder recorder) {
        dropped.forEach(
                (step, reason) -> recorder.skip(step, Character.toUpperCase(reason.charAt(0)) + reason.substring(1)));
    }
}
