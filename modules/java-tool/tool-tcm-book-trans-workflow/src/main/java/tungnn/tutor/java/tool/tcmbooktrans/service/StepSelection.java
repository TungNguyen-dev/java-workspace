package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepRecorder;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookReport;

record StepSelection(Set<Step> running, Map<Step, String> dropped, List<String> skipLines) {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepSelection.class);

    static StepSelection of(TcmBookTranslationRequest request, StepChats chats) {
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
        var reasons = new EnumMap<Step, String>(Step.class);
        var lines = new ArrayList<String>();
        for (var step : dropped) {
            LOGGER.warn("[{}] Skipped: {}", step.cliName(), reason);
            reasons.put(step, reason);
            lines.add(skipLine(request, step));
        }
        return new StepSelection(running, reasons, lines);
    }

    private static Set<Step> droppedBy(TcmBookTranslationRequest request, StepChats chats) {
        var dropped = EnumSet.noneOf(Step.class);
        if (request.usesClaudeSkill()) {
            // the skill repairs the OCR errors and its translation needs no polishing
            dropped.add(Step.CLEAN_MARKDOWN);
            dropped.add(Step.REFINE_TRANSLATION);
        } else if (request.runs(Step.REFINE_TRANSLATION)
                && (request.usesClaudeSession() || chats.usesClaude(Step.TRANSLATE_SEGMENTS))) {
            dropped.add(Step.REFINE_TRANSLATION);
        }
        dropped.retainAll(request.steps());
        return dropped;
    }

    private static String reasonFor(TcmBookTranslationRequest request) {
        return request.usesClaudeSkill()
                ? TcmBookReport.CLAUDE_SKILL_SKIP
                : "skipped because the translation uses Claude";
    }

    private static String skipLine(TcmBookTranslationRequest request, Step step) {
        return request.usesClaudeSkill()
                ? step.cliName() + ": " + TcmBookReport.CLAUDE_SKILL_SKIP
                : TcmBookReport.CLAUDE_POLISH_SKIP;
    }

    private static String names(Set<Step> steps) {
        return steps.stream().map(Step::cliName).collect(Collectors.joining(" and "));
    }

    TcmBookTranslationRequest applyTo(TcmBookTranslationRequest request) {
        return dropped.isEmpty() ? request : request.withSteps(running);
    }

    void recordSkips(StepRecorder recorder) {
        dropped.forEach(
                (step, reason) -> recorder.skip(step, Character.toUpperCase(reason.charAt(0)) + reason.substring(1)));
    }
}
