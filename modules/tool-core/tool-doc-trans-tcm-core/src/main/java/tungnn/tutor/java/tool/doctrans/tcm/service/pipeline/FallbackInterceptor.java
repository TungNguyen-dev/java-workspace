package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GateResult;
import tungnn.tutor.java.tool.doctrans.tcm.step.PipelineState;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepContextKeys;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepOutcome;
import tungnn.tutor.java.tool.doctrans.tcm.step.WorkflowStep;
import tungnn.tutor.java.tool.doctrans.tcm.util.ErrorUtils;

public final class FallbackInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(FallbackInterceptor.class);

    private static StepOutcome discard(
            PipelineState state,
            StepId step,
            MarkdownDocument documentBefore,
            Path fileBefore,
            GateResult gate,
            Path output,
            List<String> details) {
        state.revertTo(documentBefore, fileBefore);
        state.skipped()
                .add(step.cliName()
                        + ": output discarded, the previous result is kept ("
                        + String.join("; ", gate.problems())
                        + ")");
        LOGGER.warn("[{}] Output discarded, continuing with the previous result", step.cliName());
        return new StepOutcome(gate.asWarning(), documentBefore, output, details);
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!(step instanceof WorkflowStep runnerStep) || !runnerStep.step().bestEffort()) {
            next.proceed();
            return;
        }
        var state = ctx.require(StepContextKeys.STATE);
        var documentBefore = state.document();
        var fileBefore = state.current();
        try {
            next.proceed();
        } catch (IOException | RuntimeException e) {
            var failed = new GateResult(
                    runnerStep.step().cliName(),
                    List.of("the step failed: " + ErrorUtils.describe(e)),
                    List.of(),
                    false);
            ctx.put(
                    StepContextKeys.OUTCOME,
                    discard(state, runnerStep.step(), documentBefore, fileBefore, failed, null, List.of()));
            return;
        }
        var outcome = ctx.require(StepContextKeys.OUTCOME);
        if (outcome.gate() == null || outcome.gate().passed()) {
            return;
        }
        ctx.put(
                StepContextKeys.OUTCOME,
                discard(
                        state,
                        runnerStep.step(),
                        documentBefore,
                        fileBefore,
                        outcome.gate(),
                        outcome.output(),
                        outcome.details()));
    }
}
