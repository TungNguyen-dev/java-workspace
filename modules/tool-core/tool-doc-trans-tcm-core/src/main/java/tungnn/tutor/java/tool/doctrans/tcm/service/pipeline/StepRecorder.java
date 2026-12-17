package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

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
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GateResult;
import tungnn.tutor.java.tool.doctrans.tcm.service.StepChats;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.StepReport;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.StepStatus;
import tungnn.tutor.java.tool.doctrans.tcm.util.ErrorUtils;

public final class StepRecorder {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepRecorder.class);

    private final StepChats chats;
    private final Map<String, StepReport> reports = new LinkedHashMap<>();
    private String name;
    private StepId step;
    private Integer blocksBefore;
    private long startNanos;
    private boolean cacheHit;

    public StepRecorder(StepChats chats) {
        this.chats = chats;
    }

    public void begin(String name, StepId step, MarkdownDocument before) {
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

    public void skip(StepId skipped, String reason) {
        reports.put(skipped.cliName(), StepReport.without(skipped, StepStatus.SKIPPED, reason));
    }

    public List<StepReport> build(Set<StepId> selected) {
        var result = new ArrayList<StepReport>();
        for (var s : StepId.values()) {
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
