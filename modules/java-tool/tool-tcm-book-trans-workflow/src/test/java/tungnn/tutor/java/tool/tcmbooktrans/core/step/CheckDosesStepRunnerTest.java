package tungnn.tutor.java.tool.tcmbooktrans.core.step;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GatePolicy;

class CheckDosesStepRunnerTest {

    @TempDir
    Path dir;

    @Test
    void shouldTurnAnInternalFailureIntoAWarningInsteadOfStoppingTheRun() {
        var state = new PipelineState(
                dir, "book", LanguageCode.VI, EnumSet.of(Step.CHECK_DOSES), GatePolicy.defaults(), new ArrayList<>());

        var outcome = new CheckDosesStepRunner().run(state);

        assertThat(outcome.gate().warning()).isTrue();
        assertThat(outcome.gate().render()).startsWith("WARN check-doses").contains("could not run");
        assertThat(outcome.output()).isNull();
    }
}
