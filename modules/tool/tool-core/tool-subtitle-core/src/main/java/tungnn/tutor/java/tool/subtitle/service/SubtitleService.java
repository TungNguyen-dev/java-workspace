package tungnn.tutor.java.tool.subtitle.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import tungnn.tutor.java.tool.subtitle.config.SubtitleConfig;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.Transcript;
import tungnn.tutor.java.tool.subtitle.core.engine.SpeechToTextEngine;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperCppEngine;
import tungnn.tutor.java.tool.subtitle.core.format.SubtitleFormat;
import tungnn.tutor.java.tool.subtitle.core.media.AudioExtractor;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleMuxer;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleTrack;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;

public class SubtitleService {

    private final SpeechToTextEngine engine;
    private final AudioExtractor extractor;
    private final SubtitleMuxer muxer;

    public SubtitleService(SpeechToTextEngine engine, AudioExtractor extractor, SubtitleMuxer muxer) {
        this.engine = engine;
        this.extractor = extractor;
        this.muxer = muxer;
    }

    public static SubtitleService create(SubtitleConfig config, CommandRunner runner) {
        return new SubtitleService(
                new WhisperCppEngine(config.whisper(), runner),
                new AudioExtractor(config.ffmpegPath(), config.ffprobePath(), config.timeout(), runner),
                new SubtitleMuxer(config.ffmpegPath(), config.ffprobePath(), config.timeout(), runner));
    }

    public SubtitleResult generate(SubtitleRequest request) {
        var video = request.video();
        // fails on an unsupported container before the slow transcription
        var muxFormat = request.mux() ? muxer.inputFormat(video) : null;

        var transcript = transcribe(video, request.options());

        var fileName = video.getFileName().toString();
        var dot = fileName.lastIndexOf('.');
        var name = dot > 0 ? fileName.substring(0, dot) : fileName;
        var outputDir = request.outputDir();
        createDirectories(outputDir);
        var prefix = name + "." + transcript.language() + ".";
        var srt = outputDir.resolve(prefix + SubtitleFormat.SRT.extension());
        var vtt = outputDir.resolve(prefix + SubtitleFormat.VTT.extension());
        SubtitleFormat.SRT.write(transcript, srt);
        SubtitleFormat.VTT.write(transcript, vtt);

        // ffmpeg rejects a subtitle input without any cue
        if (muxFormat == null || transcript.cues().isEmpty()) {
            return new SubtitleResult(transcript, srt, vtt, null);
        }
        var muxed = outputDir.resolve(name + ".subtitled" + fileName.substring(dot));
        var track = new SubtitleTrack(
                muxFormat == SubtitleFormat.VTT ? vtt : srt,
                transcript.language(),
                Locale.of(transcript.language()).getDisplayLanguage(Locale.ENGLISH));
        muxer.mux(video, List.of(track), muxed);
        return new SubtitleResult(transcript, srt, vtt, muxed);
    }

    private Transcript transcribe(Path video, TranscribeOptions options) {
        Path wavFile = null;
        try {
            wavFile = Files.createTempFile("subtitle-", ".wav");
            extractor.extract(video, wavFile);
            return engine.transcribe(wavFile, options);
        } catch (IOException e) {
            throw new SubtitleException("Failed to create a temporary audio file", e);
        } finally {
            delete(wavFile);
        }
    }

    private static void createDirectories(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            throw new SubtitleException("Failed to create the output directory: " + directory, e);
        }
    }

    private static void delete(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // best-effort cleanup of the temporary audio file
        }
    }
}
