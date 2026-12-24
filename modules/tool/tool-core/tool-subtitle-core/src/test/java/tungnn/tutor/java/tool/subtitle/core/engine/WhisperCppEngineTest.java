package tungnn.tutor.java.tool.subtitle.core.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.subtitle.FakeCommandRunner;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;

class WhisperCppEngineTest {

    @TempDir
    Path dir;

    private final FakeCommandRunner runner = new FakeCommandRunner();
    private Path model;

    @BeforeEach
    void createModel() throws IOException {
        model = Files.writeString(dir.resolve("model.bin"), "model");
    }

    private WhisperCppEngine engine(Path modelFile, Integer threads) {
        return new WhisperCppEngine(
                new WhisperConfig("whisper-cli", modelFile, threads, Duration.ofMinutes(1)), runner);
    }

    @Test
    void parsesSegmentsAndSkipsEmptyOnes() {
        var transcript = engine(model, null).transcribe(dir.resolve("a.wav"), new TranscribeOptions(null));

        assertThat(transcript.language()).isEqualTo("vi");
        assertThat(transcript.cues())
                .containsExactly(
                        new Cue(Duration.ZERO, Duration.ofMillis(1500), "Xin chào"),
                        new Cue(Duration.ofMillis(3661001), Duration.ofMillis(3662050), "các bạn"));
    }

    @Test
    void buildsCommandWithAutoLanguageAndRemovesTempOutput() {
        engine(model, null).transcribe(dir.resolve("a.wav"), new TranscribeOptions("AUTO"));

        var command = runner.command("whisper-cli");
        assertThat(command)
                .containsSubsequence(
                        "-m", model.toString(), "-f", dir.resolve("a.wav").toString(), "-l", "auto", "-oj")
                .contains("-np")
                .doesNotContain("-t");
        assertThat(Path.of(command.get(command.indexOf("-of") + 1)).getParent()).doesNotExist();
    }

    @Test
    void passesLanguageAndThreads() {
        engine(model, 4).transcribe(dir.resolve("a.wav"), new TranscribeOptions("en"));

        assertThat(runner.command("whisper-cli"))
                .containsSubsequence("-l", "en")
                .containsSubsequence("-t", "4");
    }

    @Test
    void reportsStderrOnFailure() {
        runner.failingProgram = "whisper-cli";

        assertThatThrownBy(() -> engine(model, null).transcribe(dir.resolve("a.wav"), new TranscribeOptions(null)))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("exit code 1")
                .hasMessageContaining("boom");
    }

    @Test
    void reportsMissingOrInvalidOutput() {
        runner.whisperJson = null;
        assertThatThrownBy(() -> engine(model, null).transcribe(dir.resolve("a.wav"), new TranscribeOptions(null)))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("no transcript");

        runner.whisperJson = "not json";
        assertThatThrownBy(() -> engine(model, null).transcribe(dir.resolve("a.wav"), new TranscribeOptions(null)))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("Invalid whisper.cpp output");
    }

    @Test
    void rejectsMissingModel() {
        var missing = dir.resolve("missing.bin");

        assertThatThrownBy(() -> engine(missing, null).transcribe(dir.resolve("a.wav"), new TranscribeOptions(null)))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("model file not found");
        assertThat(runner.commands).isEmpty();
    }
}
