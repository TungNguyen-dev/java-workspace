package tungnn.tutor.java.tool.subtitle.core.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.subtitle.FakeCommandRunner;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;

class AudioExtractorTest {

    @TempDir
    Path dir;

    private final FakeCommandRunner runner = new FakeCommandRunner();
    private final AudioExtractor extractor = new AudioExtractor("ffmpeg", "ffprobe", Duration.ofMinutes(1), runner);

    @Test
    void extractsMonoWav() throws IOException {
        var video = Files.writeString(dir.resolve("a.mp4"), "video");
        var wav = dir.resolve("a.wav");

        extractor.extract(video, wav);

        assertThat(runner.command("ffmpeg"))
                .containsExactly(
                        "ffmpeg",
                        "-y",
                        "-i",
                        video.toString(),
                        "-vn",
                        "-ac",
                        "1",
                        "-ar",
                        "16000",
                        "-c:a",
                        "pcm_s16le",
                        wav.toString());
    }

    @Test
    void rejectsVideoWithoutAudio() throws IOException {
        var video = Files.writeString(dir.resolve("a.mp4"), "video");
        runner.audioStreams = "";

        assertThatThrownBy(() -> extractor.extract(video, dir.resolve("a.wav")))
                .isInstanceOf(NoAudioStreamException.class);
        assertThat(runner.commands).hasSize(1);
    }

    @Test
    void rejectsMissingVideoAndReportsFfmpegFailure() throws IOException {
        assertThatThrownBy(() -> extractor.extract(dir.resolve("none.mp4"), dir.resolve("a.wav")))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("not found");

        var video = Files.writeString(dir.resolve("a.mp4"), "video");
        runner.failingProgram = "ffmpeg";
        assertThatThrownBy(() -> extractor.extract(video, dir.resolve("a.wav")))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("boom");
    }
}
