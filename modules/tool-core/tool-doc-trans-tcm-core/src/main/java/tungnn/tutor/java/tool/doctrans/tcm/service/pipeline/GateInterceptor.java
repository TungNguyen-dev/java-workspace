package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GateResult;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateException;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepContextKeys;
import tungnn.tutor.java.tool.doctrans.tcm.step.WorkflowStep;

public final class GateInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(GateInterceptor.class);

    private final List<GateResult> gates;

    public GateInterceptor(List<GateResult> gates) {
        this.gates = gates;
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        next.proceed();
        if (!(step instanceof WorkflowStep)) {
            return;
        }
        var result = ctx.require(StepContextKeys.OUTCOME).gate();
        gates.add(result);
        LOGGER.info("Gate {}", result.render());
        if (result.warning()) {
            LOGGER.warn("Gate {}", result.render());
        } else if (!result.passed()) {
            throw new QualityGateException(
                    result, ctx.require(StepContextKeys.STATE).runDir());
        }
    }
}
