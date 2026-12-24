package tungnn.tutor.java.tool.subtitle.core.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.jackson.JsonException;
import tungnn.tutor.java.jackson.JsonMapperUtils;
import tungnn.tutor.java.jackson.JsonUtils;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.Transcript;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;

public class WhisperCppEngine implements SpeechToTextEngine {

    private static final JsonMapper MAPPER = JsonMapperUtils.createJsonMapper();

    private final WhisperConfig config;
    private final CommandRunner runner;

    public WhisperCppEngine(WhisperConfig config, CommandRunner runner) {
        this.config = config;
        this.runner = runner;
    }

    @Override
    public Transcript transcribe(Path wavFile, TranscribeOptions options) {
        if (!Files.isRegularFile(config.model())) {
            throw new SubtitleException("Whisper model file not found: " + config.model());
        }
        Path workDir = null;
        Path json = null;
        try {
            workDir = Files.createTempDirectory("whisper-");
            var prefix = workDir.resolve("transcript");
            json = workDir.resolve("transcript.json");
            var result = runner.run(command(wavFile, options, prefix), config.timeout());
            if (result.exitCode() != 0) {
                throw new SubtitleException(
                        "whisper.cpp failed with exit code " + result.exitCode() + ": " + result.stderrTail());
            }
            if (!Files.isRegularFile(json)) {
                throw new SubtitleException("whisper.cpp wrote no transcript: " + result.stderrTail());
            }
            // whisper.cpp can split a multi-byte character between segments; decoding this way replaces the
            // broken bytes instead of rejecting the whole file
            return parse(new String(Files.readAllBytes(json), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new SubtitleException("Failed to read the whisper.cpp output", e);
        } finally {
            delete(json);
            delete(workDir);
        }
    }

    private List<String> command(Path wavFile, TranscribeOptions options, Path prefix) {
        var command = new ArrayList<>(List.of(
                config.cliPath(),
                "-m",
                config.model().toAbsolutePath().toString(),
                "-f",
                wavFile.toAbsolutePath().toString(),
                "-l",
                options.languageOrAuto(),
                "-oj",
                "-of",
                prefix.toString(),
                "-np"));
        if (config.threads() != null) {
            command.add("-t");
            command.add(config.threads().toString());
        }
        return command;
    }

    private static Transcript parse(String json) {
        try {
            var output = JsonUtils.fromJson(MAPPER, json, Output.class);
            if (output.transcription() == null) {
                throw new SubtitleException("whisper.cpp output has no transcription");
            }
            var cues = output.transcription().stream()
                    .filter(segment -> segment.text() != null && !segment.text().isBlank())
                    .map(segment -> new Cue(
                            Duration.ofMillis(segment.offsets().from()),
                            Duration.ofMillis(segment.offsets().to()),
                            segment.text()))
                    .toList();
            var language = output.result() == null ? null : output.result().language();
            return new Transcript(language, cues);
        } catch (JsonException | IllegalArgumentException | NullPointerException e) {
            throw new SubtitleException("Invalid whisper.cpp output", e);
        }
    }

    private static void delete(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // best-effort cleanup of temporary files
        }
    }

    private record Output(Result result, List<Segment> transcription) {}

    private record Result(String language) {}

    private record Segment(Offsets offsets, String text) {}

    private record Offsets(long from, long to) {}
}
