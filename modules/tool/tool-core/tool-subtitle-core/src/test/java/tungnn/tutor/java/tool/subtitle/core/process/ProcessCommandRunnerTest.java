package tungnn.tutor.java.tool.subtitle.core.process;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;

class ProcessCommandRunnerTest {

    private final ProcessCommandRunner runner = new ProcessCommandRunner();
    private final String java =
            Path.of(System.getProperty("java.home"), "bin", "java").toString();

    @Test
    void capturesExitCodeAndStderr() {
        var result = runner.run(List.of(java, "-version"), Duration.ofSeconds(30));

        assertThat(result.exitCode()).isZero();
        assertThat(result.stderrTail()).contains("version");
    }

    @Test
    void failsWhenTheProgramIsMissing() {
        assertThatThrownBy(() -> runner.run(List.of("no-such-program-subtitle"), Duration.ofSeconds(1)))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("Failed to start");
    }

    @Test
    void killsTheProcessOnTimeout() {
        assertThatThrownBy(() -> runner.run(List.of(java, "-version"), Duration.ZERO))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("timed out");
    }
}
