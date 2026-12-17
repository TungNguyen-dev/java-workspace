package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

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
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.tcmbooktrans.service.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.StepReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.StepStatus;
import tungnn.tutor.java.tool.tcmbooktrans.util.ErrorUtils;

public final class StepRecorder {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepRecorder.class);

    private final StepChats chats;
    private final Map<String, StepReport> reports = new LinkedHashMap<>();
    private String name;
    private Step step;
    private Integer blocksBefore;
    private long startNanos;
    private boolean cacheHit;
    private boolean inactive;

    public StepRecorder(StepChats chats) {
        this.chats = chats;
    }

    public void begin(String name, Step step, MarkdownDocument before, boolean inactive) {
        this.inactive = inactive;
        this.name = name;
        this.step = step;
        this.blocksBefore = before == null ? null : before.blocks().size();
        this.startNanos = System.nanoTime();
        this.cacheHit = false;
    }

    public void cacheHit() {
        cacheHit = true;
    }

    public GateResult finish(GateResult gate, MarkdownDocument after, Path output, List<String> details) {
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

    public void fail(Throwable error) {
        if (name == null) {
            return;
        }
        store(StepStatus.FAILED, null, null, null, List.of("Error: " + ErrorUtils.describe(error)));
    }

    public void skip(Step skipped, String reason) {
        reports.put(skipped.cliName(), StepReport.without(skipped, StepStatus.SKIPPED, reason));
    }

    public List<StepReport> build(Set<Step> selected) {
        var result = new ArrayList<StepReport>();
        for (var s : Step.values()) {
            var report = reports.get(s.cliName());
            if (report == null) {
                report = StepReport.without(
                        s,
                        selected.contains(s) || !s.selectable() ? StepStatus.NOT_RUN : StepStatus.NOT_SELECTED,
                        null);
            }
            result.add(report);
        }
        return result;
    }

    private void store(StepStatus status, String output, Integer after, GateResult gate, List<String> details) {
        var previous = reports.get(name);
        if (inactive && status == StepStatus.DONE) {
            // the step only did its mandatory part (reading the source), its optional part did not run
            var wasSkipped = previous != null && previous.status() == StepStatus.SKIPPED;
            status = wasSkipped ? StepStatus.SKIPPED : StepStatus.NOT_SELECTED;
            if (wasSkipped) {
                var merged = new ArrayList<>(previous.details());
                merged.addAll(details);
                details = merged;
            }
        }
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
                        step == null ? null : step.stage().text(),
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
