package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.infra.pipeline.Pipeline;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;
import tungnn.tutor.java.tool.doctrans.tcm.service.StepChats;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.StepStatus;
import tungnn.tutor.java.tool.doctrans.tcm.step.PipelineState;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepContextKeys;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepOutcome;
import tungnn.tutor.java.tool.doctrans.tcm.step.WorkflowStep;

class SkipInterceptorTest {

    private final StepRecorder recorder = new StepRecorder(StepChats.of(step -> ConfiguredChat.of((s, u) -> u)));
    private final AtomicBoolean ran = new AtomicBoolean();

    private WorkflowStep refine(boolean selected, String skipReason) {
        return new WorkflowStep() {
            @Override
            public StepId step() {
                return StepId.REFINE_TRANSLATION;
            }

            @Override
            public boolean selected(PipelineState state) {
                return selected;
            }

            @Override
            public String description(PipelineState state) {
                return "refine";
            }

            @Override
            public Optional<String> skipReason(PipelineState state) {
                return Optional.ofNullable(skipReason);
            }

            @Override
            public StepOutcome run(PipelineState state) throws IOException {
                ran.set(true);
                return new StepOutcome(null, null, null, List.of());
            }
        };
    }

    private PipelineState runWith(WorkflowStep step) throws Exception {
        var state = new PipelineState(
                Path.of("run"),
                "book",
                LanguageCode.VI,
                EnumSet.of(StepId.REFINE_TRANSLATION),
                GatePolicy.defaults(),
                new ArrayList<>());
        Pipeline.builder()
                .intercept(new SkipInterceptor(recorder))
                .step(step)
                .build()
                .run(new PipelineContext("run").put(StepContextKeys.STATE, state));
        return state;
    }

    @Test
    void shouldRunAStepThatIsSelectedAndHasNoReasonToSkip() throws Exception {
        runWith(refine(true, null));

        assertThat(ran).isTrue();
    }

    @Test
    void shouldLeaveAStepThatIsNotSelectedUntouched() throws Exception {
        var state = runWith(refine(false, "never read"));

        assertThat(ran).isFalse();
        assertThat(state.skipped()).isEmpty();
        assertThat(recorder.build(EnumSet.noneOf(StepId.class)))
                .filteredOn(report -> report.name().equals("refine-translation"))
                .singleElement()
                .satisfies(report -> assertThat(report.status()).isEqualTo(StepStatus.NOT_SELECTED));
    }

    @Test
    void shouldRecordTheReasonOfAStepThatSkipsItself() throws Exception {
        var state = runWith(refine(true, "only available for the target language VI"));

        assertThat(ran).isFalse();
        assertThat(state.skipped()).containsExactly("refine-translation: only available for the target language VI");
        assertThat(recorder.build(EnumSet.of(StepId.REFINE_TRANSLATION)))
                .filteredOn(report -> report.name().equals("refine-translation"))
                .singleElement()
                .satisfies(report -> assertThat(report.status()).isEqualTo(StepStatus.SKIPPED));
    }
}
