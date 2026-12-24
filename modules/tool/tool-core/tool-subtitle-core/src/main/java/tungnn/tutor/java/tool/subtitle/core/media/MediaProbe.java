package tungnn.tutor.java.tool.subtitle.core.media;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;

record MediaProbe(String ffprobePath, Duration timeout, CommandRunner runner) {

    long countStreams(Path media, String type) {
        var result = runner.run(
                List.of(
                        ffprobePath,
                        "-v",
                        "error",
                        "-select_streams",
                        type,
                        "-show_entries",
                        "stream=index",
                        "-of",
                        "csv=p=0",
                        media.toAbsolutePath().toString()),
                timeout);
        if (result.exitCode() != 0) {
            throw new SubtitleException(
                    "ffprobe failed with exit code " + result.exitCode() + ": " + result.stderrTail());
        }
        return result.stdout().lines().filter(line -> !line.isBlank()).count();
    }
}
