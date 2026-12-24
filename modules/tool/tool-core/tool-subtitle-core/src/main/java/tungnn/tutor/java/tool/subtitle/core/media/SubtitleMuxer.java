package tungnn.tutor.java.tool.subtitle.core.media;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.format.SubtitleFormat;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;

public class SubtitleMuxer {

    private final String ffmpegPath;
    private final Duration timeout;
    private final CommandRunner runner;
    private final MediaProbe probe;

    public SubtitleMuxer(String ffmpegPath, String ffprobePath, Duration timeout, CommandRunner runner) {
        this.ffmpegPath = ffmpegPath;
        this.timeout = timeout;
        this.runner = runner;
        this.probe = new MediaProbe(ffprobePath, timeout, runner);
    }

    public SubtitleFormat inputFormat(Path video) {
        return Container.of(video).inputFormat;
    }

    public void mux(Path video, List<SubtitleTrack> tracks, Path output) {
        if (tracks.isEmpty()) {
            throw new IllegalArgumentException("At least one subtitle track is required");
        }
        var container = Container.of(output);
        if (isSameFile(video, output)) {
            throw new SubtitleException("Output must differ from the input video: " + output);
        }

        var command = new ArrayList<>(
                List.of(ffmpegPath, "-y", "-i", video.toAbsolutePath().toString()));
        for (var track : tracks) {
            command.add("-i");
            command.add(track.file().toAbsolutePath().toString());
        }
        command.add("-map");
        command.add("0");
        for (var input = 1; input <= tracks.size(); input++) {
            command.add("-map");
            command.add(input + ":0");
        }
        command.add("-c");
        command.add("copy");

        var existing = probe.countStreams(video, "s");
        for (var i = 0; i < tracks.size(); i++) {
            var track = tracks.get(i);
            var stream = existing + i;
            // only the added streams are encoded: existing ASS or bitmap tracks must stay as they are
            command.add("-c:s:" + stream);
            command.add(container.codec);
            command.add("-metadata:s:s:" + stream);
            command.add("language=" + LanguageCodeUtils.toIso6392(track.language()));
            if (track.title() != null && !track.title().isBlank()) {
                command.add("-metadata:s:s:" + stream);
                command.add("title=" + track.title());
            }
        }
        command.add(output.toAbsolutePath().toString());

        var result = runner.run(command, timeout);
        if (result.exitCode() != 0) {
            throw new SubtitleException(
                    "ffmpeg muxing failed with exit code " + result.exitCode() + ": " + result.stderrTail());
        }
    }

    private static boolean isSameFile(Path video, Path output) {
        if (video.toAbsolutePath().normalize().equals(output.toAbsolutePath().normalize())) {
            return true;
        }
        try {
            return Files.exists(video) && Files.exists(output) && Files.isSameFile(video, output);
        } catch (IOException e) {
            throw new SubtitleException("Failed to compare " + video + " and " + output, e);
        }
    }

    private enum Container {
        MP4("mov_text", SubtitleFormat.SRT),
        M4V("mov_text", SubtitleFormat.SRT),
        MOV("mov_text", SubtitleFormat.SRT),
        MKV("srt", SubtitleFormat.SRT),
        WEBM("webvtt", SubtitleFormat.VTT);

        private final String codec;
        private final SubtitleFormat inputFormat;

        Container(String codec, SubtitleFormat inputFormat) {
            this.codec = codec;
            this.inputFormat = inputFormat;
        }

        static Container of(Path file) {
            var name = file.getFileName().toString();
            var extension = name.substring(name.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
            for (var container : values()) {
                if (name.contains(".") && container.name().equals(extension)) {
                    return container;
                }
            }
            throw new SubtitleException(
                    "Unsupported container for soft subtitles: " + name + " (use mp4, m4v, mov, mkv or webm)");
        }
    }
}
