package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.tcmbooktrans.core.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.StepReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.StepStatus;

final class StepRecorder {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepRecorder.class);

    private final StepChats chats;
    private final Map<String, StepReport> reports = new LinkedHashMap<>();
    private String name;
    private Step step;
    private Integer blocksBefore;
    private long startNanos;
    private boolean cacheHit;

    StepRecorder(StepChats chats) {
        this.chats = chats;
    }

    void begin(String name, Step step, MarkdownDocument before) {
        this.name = name;
        this.step = step;
        this.blocksBefore = before == null ? null : before.blocks().size();
        this.startNanos = System.nanoTime();
        this.cacheHit = false;
    }

    void cacheHit() {
        cacheHit = true;
    }

    GateResult finish(GateResult gate, MarkdownDocument after, Path output, List<String> details) {
        var status = gate == null || gate.passed()
                ? StepStatus.DONE
                : gate.warning() ? StepStatus.WARNING : StepStatus.FAILED;
        store(
                status,
                output == null ? null : output.getFileName().toString(),
                after == null ? null : after.blocks().size(),
                gate,
                details);
        return gate;
    }

    void fail(Throwable error) {
        if (name == null) {
            return;
        }
        store(StepStatus.FAILED, null, null, null, List.of("Error: " + ErrorUtils.describe(error)));
    }

    void skip(Step skipped, String reason) {
        reports.put(
                skipped.cliName(),
                StepReport.without(skipped.cliName(), StepStatus.SKIPPED, skipped.usesLlm(), reason));
    }

    List<StepReport> build(Set<Step> selected) {
        var result = new ArrayList<StepReport>();
        for (var s : Step.values()) {
            var report = reports.get(s.cliName());
            if (report == null) {
                report = StepReport.without(
                        s.cliName(),
                        selected.contains(s) || !s.selectable() ? StepStatus.NOT_RUN : StepStatus.NOT_SELECTED,
                        s.usesLlm(),
                        null);
            }
            result.add(report);
        }
        return result;
    }

    private void store(StepStatus status, String output, Integer after, GateResult gate, List<String> details) {
        var usage = step != null && step.usesLlm() ? chats.usageLine(step) : null;
        if (usage != null) {
            LOGGER.info("Usage {}", usage);
        }
        var cache = cacheHit ? "step output reused" : step == null ? null : chats.cacheLine(step);
        var elapsed = Duration.ofNanos(System.nanoTime() - startNanos);
        reports.put(
                name,
                new StepReport(
                        name,
                        status,
                        output,
                        blocksBefore,
                        after,
                        elapsed,
                        gate,
                        details,
                        step != null && step.usesLlm(),
                        usage,
                        cache));
        name = null;
        step = null;
    }
}
