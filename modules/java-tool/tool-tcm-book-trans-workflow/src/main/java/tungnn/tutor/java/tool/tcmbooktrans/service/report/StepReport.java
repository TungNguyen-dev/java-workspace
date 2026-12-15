package tungnn.tutor.java.tool.tcmbooktrans.service.report;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;

public record StepReport(
        String name,
        String stage,
        StepStatus status,
        String outputFile,
        Integer blocksBefore,
        Integer blocksAfter,
        Duration elapsed,
        GateResult gate,
        List<String> details,
        boolean usesLlm,
        String llmUsage,
        String cache) {

    public StepReport {
        details = List.copyOf(details);
    }

    public static StepReport without(Step step, StepStatus status, String reason) {
        return new StepReport(
                step.cliName(),
                step.stage().text(),
                status,
                null,
                null,
                null,
                null,
                null,
                reason == null ? List.of() : List.of(reason),
                step.usesLlm(),
                null,
                null);
    }

    public String render(int index) {
        var sb = new StringBuilder("### ")
                .append(index)
                .append(". ")
                .append(name);
        if (stage != null) {
            sb.append(" (").append(stage).append(')');
        }
        sb.append(" — ");
        sb.append(status.text());
        if (elapsed != null) {
            sb.append(String.format(Locale.ROOT, " (%.1f s)", elapsed.toMillis() / 1000.0));
        }
        sb.append('\n');
        var body = new StringBuilder();
        if (outputFile != null) {
            body.append("- Output: ").append(outputFile);
            if (blocksBefore != null && blocksAfter != null) {
                body.append(" (blocks ")
                        .append(blocksBefore)
                        .append(" -> ")
                        .append(blocksAfter)
                        .append(')');
            } else if (blocksAfter != null) {
                body.append(" (blocks ").append(blocksAfter).append(')');
            }
            body.append('\n');
        }
        if (gate != null) {
            body.append("- Gate: ").append(gate.render()).append('\n');
        }
        details.forEach(d -> body.append("- ").append(d).append('\n'));
        if (status == StepStatus.DONE || status == StepStatus.WARNING || status == StepStatus.FAILED) {
            body.append("- LLM: ")
                    .append(!usesLlm ? "not used" : llmUsage == null ? "0 calls" : llmUsage)
                    .append('\n');
        }
        if (cache != null) {
            body.append("- Cache: ").append(cache).append('\n');
        }
        return body.isEmpty() ? sb.toString() : sb.append('\n').append(body).toString();
    }
}
