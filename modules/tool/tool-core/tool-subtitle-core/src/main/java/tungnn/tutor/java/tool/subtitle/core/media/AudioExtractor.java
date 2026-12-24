package tungnn.tutor.java.tool.subtitle.core.media;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;

public class AudioExtractor {

    private final String ffmpegPath;
    private final Duration timeout;
    private final CommandRunner runner;
    private final MediaProbe probe;

    public AudioExtractor(String ffmpegPath, String ffprobePath, Duration timeout, CommandRunner runner) {
        this.ffmpegPath = ffmpegPath;
        this.timeout = timeout;
        this.runner = runner;
        this.probe = new MediaProbe(ffprobePath, timeout, runner);
    }

    public void extract(Path video, Path wavFile) {
        if (!Files.isRegularFile(video)) {
            throw new SubtitleException("Video file not found: " + video);
        }
        if (probe.countStreams(video, "a") == 0) {
            throw new NoAudioStreamException(video);
        }
        var result = runner.run(
                List.of(
                        ffmpegPath,
                        "-y",
                        "-i",
                        video.toAbsolutePath().toString(),
                        "-vn",
                        "-ac",
                        "1",
                        "-ar",
                        "16000",
                        "-c:a",
                        "pcm_s16le",
                        wavFile.toAbsolutePath().toString()),
                timeout);
        if (result.exitCode() != 0) {
            throw new SubtitleException(
                    "ffmpeg audio extraction failed with exit code " + result.exitCode() + ": " + result.stderrTail());
        }
    }
}
