package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.advisor.cache.CacheKeyUtils;
import tungnn.tutor.java.ai.advisor.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.cache.CachedBlock;
import tungnn.tutor.java.tool.doctrans.tcm.core.cache.CachedStep;
import tungnn.tutor.java.tool.doctrans.tcm.core.cache.StepCache;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;
import tungnn.tutor.java.tool.doctrans.tcm.service.StepChats;
import tungnn.tutor.java.tool.doctrans.tcm.step.PipelineState;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepOutcome;
import tungnn.tutor.java.tool.doctrans.tcm.step.WorkflowStep;

public record StepCaching(StepCache cache, CacheMode mode, StepChats chats, GatePolicy gatePolicy) {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepCaching.class);

    private static final String VERSION = "3";

    public Optional<String> keyOf(WorkflowStep runner, PipelineState state) {
        if (mode == CacheMode.OFF) {
            return Optional.empty();
        }
        var step = runner.step();
        try {
            // VERSION must be bumped when a code change alters a step output for the same input and
            // prompt
            return runner.cacheFingerprint(state)
                    .flatMap(fingerprint -> runner.modelKey()
                            .or(() -> chats.modelKey(step))
                            .map(model -> CacheKeyUtils.sha256(
                                    VERSION,
                                    step.cliName(),
                                    model,
                                    gatePolicy.toString(),
                                    fingerprint,
                                    state.document() == null
                                            ? ""
                                            : String.valueOf(state.document().blocks()))));
        } catch (RuntimeException e) {
            // the step itself reports the problem, and may be allowed to fail without stopping the run
            LOGGER.warn("[{}] Running without the step cache: {}", step.cliName(), e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<CachedStep> find(StepId step, String key) {
        if (mode == CacheMode.REFRESH) {
            // dropped before the step runs, so a failed refresh cannot bring the replaced output back
            cache.evict(step, key);
        }
        return mode.reads() ? cache.find(step, key) : Optional.empty();
    }

    public void save(WorkflowStep runner, PipelineState state, String key, StepOutcome outcome, int skippedFrom) {
        if (outcome.gate() != null && !outcome.gate().passed()) {
            return;
        }
        var blocks = outcome.document().blocks().stream().map(CachedBlock::of).toList();
        var skipped =
                List.copyOf(state.skipped().subList(skippedFrom, state.skipped().size()));
        runner.snapshot()
                .ifPresent(snapshot -> cache.save(
                        runner.step(),
                        key,
                        new CachedStep(
                                blocks,
                                outcome.gate(),
                                outcome.details(),
                                skipped,
                                snapshot.successfulSections(),
                                snapshot.fixes())));
    }
}
