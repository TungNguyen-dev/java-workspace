package tungnn.tutor.java.tool.subtitle.service;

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
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperConfig;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperCppEngine;
import tungnn.tutor.java.tool.subtitle.core.media.AudioExtractor;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleMuxer;

class SubtitleServiceTest {

    @TempDir
    Path dir;

    private final FakeCommandRunner runner = new FakeCommandRunner();
    private SubtitleService service;

    @BeforeEach
    void createService() throws IOException {
        var model = Files.writeString(dir.resolve("model.bin"), "model");
        var timeout = Duration.ofMinutes(1);
        service = new SubtitleService(
                new WhisperCppEngine(new WhisperConfig("whisper-cli", model, null, timeout), runner),
                new AudioExtractor("ffmpeg", "ffprobe", timeout, runner),
                new SubtitleMuxer("ffmpeg", "ffprobe", timeout, runner));
    }

    private Path video(String name) throws IOException {
        return Files.writeString(dir.resolve(name), "video");
    }

    private Path temporaryWav() {
        var command = runner.command("whisper-cli");
        return Path.of(command.get(command.indexOf("-f") + 1));
    }

    @Test
    void writesSubtitlesAndMuxedVideoNextToTheInput() throws IOException {
        var result = service.generate(new SubtitleRequest(video("talk.mp4"), null, null, true));

        assertThat(result.srt()).isEqualTo(dir.resolve("talk.vi.srt")).exists();
        assertThat(result.vtt()).isEqualTo(dir.resolve("talk.vi.vtt")).exists();
        assertThat(result.muxedVideo())
                .isEqualTo(dir.resolve("talk.subtitled.mp4"))
                .exists();
        assertThat(runner.command("ffmpeg")).contains(result.srt().toString(), "title=Vietnamese");
        assertThat(temporaryWav()).doesNotExist();
    }

    @Test
    void feedsVttToWebm() throws IOException {
        var result = service.generate(new SubtitleRequest(video("talk.webm"), dir.resolve("out"), null, true));

        assertThat(runner.command("ffmpeg")).contains(result.vtt().toString());
        assertThat(result.muxedVideo()).isEqualTo(dir.resolve("out/talk.subtitled.webm"));
    }

    @Test
    void skipsMuxWhenDisabledOrSilent() throws IOException {
        var video = video("talk.avi");

        assertThat(service.generate(new SubtitleRequest(video, null, null, false))
                        .muxedVideo())
                .isNull();

        runner.whisperJson = "{\"result\":{\"language\":\"en\"},\"transcription\":[]}";
        var silent = service.generate(new SubtitleRequest(video("silent.mp4"), null, null, true));
        assertThat(silent.muxedVideo()).isNull();
        assertThat(silent.srt()).isEmptyFile();
    }

    @Test
    void removesTemporaryWavWhenTranscriptionFails() throws IOException {
        var video = video("talk.mp4");
        runner.failingProgram = "whisper-cli";

        assertThatThrownBy(() -> service.generate(new SubtitleRequest(video, null, null, true)))
                .isInstanceOf(SubtitleException.class);
        assertThat(temporaryWav()).doesNotExist();
    }

    @Test
    void rejectsUnsupportedContainerBeforeTranscribing() throws IOException {
        var video = video("talk.avi");

        assertThatThrownBy(() -> service.generate(new SubtitleRequest(video, null, null, true)))
                .isInstanceOf(SubtitleException.class);
        assertThat(runner.commands).isEmpty();
    }
}
