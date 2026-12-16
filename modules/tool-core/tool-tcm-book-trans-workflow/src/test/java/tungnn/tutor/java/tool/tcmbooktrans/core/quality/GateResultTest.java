package tungnn.tutor.java.tool.tcmbooktrans.core.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class GateResultTest {

    @Test
    void shouldBlockByDefault() {
        var gate = new GateResult("x", List.of("bad"), List.of());

        assertThat(gate.blocking()).isTrue();
        assertThat(gate.passed()).isFalse();
        assertThat(gate.warning()).isFalse();
        assertThat(gate.render()).startsWith("FAIL x");
    }

    @Test
    void shouldReportAWarningWhenNonBlockingWithProblems() {
        var gate = new GateResult("x", List.of("bad"), List.of("m: 1"), false);

        assertThat(gate.passed()).isFalse();
        assertThat(gate.warning()).isTrue();
        assertThat(gate.render()).isEqualTo("WARN x: bad (m: 1)");
    }

    @Test
    void shouldPassWhenThereAreNoProblemsEvenIfNonBlocking() {
        var gate = new GateResult("x", List.of(), List.of(), false);

        assertThat(gate.passed()).isTrue();
        assertThat(gate.warning()).isFalse();
        assertThat(gate.render()).startsWith("PASS x");
    }
}
