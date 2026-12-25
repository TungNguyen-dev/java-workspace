package tungnn.tutor.java.tool.subtitle.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import tungnn.tutor.java.tool.subtitle.config.SubtitleConfig;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.Transcript;
import tungnn.tutor.java.tool.subtitle.core.engine.SpeechToTextEngine;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperCppEngine;
import tungnn.tutor.java.tool.subtitle.core.format.SubtitleFormat;
import tungnn.tutor.java.tool.subtitle.core.media.AudioExtractor;
import tungnn.tutor.java.tool.subtitle.core.media.LanguageCodeUtils;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleMuxer;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleTrack;
import tungnn.tutor.java.tool.subtitle.core.process.CommandRunner;
import tungnn.tutor.java.tool.subtitle.core.translate.CueTranslator;
import tungnn.tutor.java.tool.subtitle.core.translate.TranslationFailedException;

public class SubtitleService {

    private final SpeechToTextEngine engine;
    private final AudioExtractor extractor;
    private final SubtitleMuxer muxer;

    private final CueTranslator translator;

    public SubtitleService(SpeechToTextEngine engine, AudioExtractor extractor, SubtitleMuxer muxer) {
        this(engine, extractor, muxer, null);
    }

    public SubtitleService(
            SpeechToTextEngine engine, AudioExtractor extractor, SubtitleMuxer muxer, CueTranslator translator) {
        this.translator = translator;
        this.engine = engine;
        this.extractor = extractor;
        this.muxer = muxer;
    }

    public static SubtitleService create(SubtitleConfig config, CommandRunner runner) {
        return create(config, runner, null);
    }

    public static SubtitleService create(SubtitleConfig config, CommandRunner runner, CueTranslator translator) {
        return new SubtitleService(
                new WhisperCppEngine(config.whisper(), runner),
                new AudioExtractor(config.ffmpegPath(), config.ffprobePath(), config.timeout(), runner),
                new SubtitleMuxer(config.ffmpegPath(), config.ffprobePath(), config.timeout(), runner),
                translator);
    }

    public SubtitleResult generate(SubtitleRequest request) {
        var video = request.video();
        if (request.translateTo() != null && translator == null) {
            throw new IllegalStateException("Translation was requested but no CueTranslator is configured");
        }
        // fails on an unsupported container before the slow transcription
        var muxFormat = request.mux() ? muxer.inputFormat(video) : null;

        var transcript = transcribe(video, request.options());

        var fileName = video.getFileName().toString();
        var dot = fileName.lastIndexOf('.');
        var name = dot > 0 ? fileName.substring(0, dot) : fileName;
        var outputDir = request.outputDir();
        createDirectories(outputDir);
        var original = write(transcript, outputDir, name);
        var translation = translate(transcript, request.translateTo(), original);
        var translated = translation == null ? null : write(translation, outputDir, name);

        Path muxed = null;
        // ffmpeg rejects a subtitle input without any cue
        if (muxFormat != null && !transcript.cues().isEmpty()) {
            muxed = outputDir.resolve(name + ".subtitled" + fileName.substring(dot));
            var tracks = new ArrayList<SubtitleTrack>();
            tracks.add(track(transcript, original, muxFormat));
            if (translation != null) {
                tracks.add(track(translation, translated, muxFormat));
            }
            muxer.mux(video, tracks, muxed);
        }
        return new SubtitleResult(
                transcript,
                original.srt(),
                original.vtt(),
                muxed,
                translation,
                translated == null ? null : translated.srt(),
                translated == null ? null : translated.vtt());
    }

    private Transcript translate(Transcript transcript, String target, SubtitleFiles original) {
        if (target == null
                || transcript.cues().isEmpty()
                || LanguageCodeUtils.toIso6392(target).equals(LanguageCodeUtils.toIso6392(transcript.language()))) {
            return null;
        }
        try {
            return translator.translate(transcript, target);
        } catch (SubtitleException e) {
            throw new TranslationFailedException(e, original.srt(), original.vtt());
        }
    }

    private static SubtitleFiles write(Transcript transcript, Path outputDir, String name) {
        var prefix = name + "." + transcript.language() + ".";
        var srt = outputDir.resolve(prefix + SubtitleFormat.SRT.extension());
        var vtt = outputDir.resolve(prefix + SubtitleFormat.VTT.extension());
        SubtitleFormat.SRT.write(transcript, srt);
        SubtitleFormat.VTT.write(transcript, vtt);
        return new SubtitleFiles(srt, vtt);
    }

    private static SubtitleTrack track(Transcript transcript, SubtitleFiles files, SubtitleFormat format) {
        return new SubtitleTrack(
                format == SubtitleFormat.VTT ? files.vtt() : files.srt(),
                transcript.language(),
                Locale.of(transcript.language()).getDisplayLanguage(Locale.ENGLISH));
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

    private record SubtitleFiles(Path srt, Path vtt) {}
}
