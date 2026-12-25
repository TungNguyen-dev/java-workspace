package tungnn.tutor.java.tool.subtitle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.subtitle.FakeCommandRunner;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.Transcript;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperConfig;
import tungnn.tutor.java.tool.subtitle.core.engine.WhisperCppEngine;
import tungnn.tutor.java.tool.subtitle.core.media.AudioExtractor;
import tungnn.tutor.java.tool.subtitle.core.media.SubtitleMuxer;
import tungnn.tutor.java.tool.subtitle.core.translate.CueTranslator;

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

    private SubtitleService translatingService(CueTranslator translator) {
        var timeout = Duration.ofMinutes(1);
        return new SubtitleService(
                new WhisperCppEngine(new WhisperConfig("whisper-cli", dir.resolve("model.bin"), null, timeout), runner),
                new AudioExtractor("ffmpeg", "ffprobe", timeout, runner),
                new SubtitleMuxer("ffmpeg", "ffprobe", timeout, runner),
                translator);
    }

    private static Transcript upperCase(Transcript source, String target) {
        return new Transcript(
                target,
                source.cues().stream()
                        .map(cue -> new Cue(cue.start(), cue.end(), cue.text().toUpperCase(Locale.ROOT)))
                        .toList());
    }

    @Test
    void writesTheTranslationNextToTheOriginalAndMuxesBothTracks() throws IOException {
        var result = translatingService(SubtitleServiceTest::upperCase)
                .generate(new SubtitleRequest(video("talk.mp4"), null, null, true, "en"));

        assertThat(result.translatedSrt()).isEqualTo(dir.resolve("talk.en.srt")).exists();
        assertThat(result.translatedVtt()).isEqualTo(dir.resolve("talk.en.vtt")).exists();
        assertThat(result.srt()).isEqualTo(dir.resolve("talk.vi.srt")).exists();
        assertThat(runner.command("ffmpeg"))
                .containsSubsequence(
                        result.srt().toString(), result.translatedSrt().toString())
                .containsSubsequence("title=Vietnamese", "title=English");
    }

    @Test
    void skipsTranslationForTheSameLanguageOrNoCues() throws IOException {
        CueTranslator failing = (source, target) -> {
            throw new AssertionError("must not translate");
        };
        var service = translatingService(failing);

        var same = service.generate(new SubtitleRequest(video("talk.mp4"), null, null, true, "vi"));
        assertThat(same.translation()).isNull();
        assertThat(same.muxedVideo()).exists();

        runner.whisperJson = "{\"result\":{\"language\":\"en\"},\"transcription\":[]}";
        var silent = service.generate(new SubtitleRequest(video("silent.mp4"), null, null, true, "vi"));
        assertThat(silent.translation()).isNull();
        assertThat(silent.translatedSrt()).isNull();
    }

    @Test
    void keepsTheOriginalSubtitlesWhenTranslationFails() throws IOException {
        CueTranslator failing = (source, target) -> {
            throw new SubtitleException("boom");
        };
        var request = new SubtitleRequest(video("talk.mp4"), null, null, true, "en");

        assertThatThrownBy(() -> translatingService(failing).generate(request))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("boom", "talk.vi.srt");
        assertThat(dir.resolve("talk.vi.srt")).exists();
        assertThat(dir.resolve("talk.subtitled.mp4")).doesNotExist();
    }

    @Test
    void refusesTranslationWithoutATranslator() throws IOException {
        var request = new SubtitleRequest(video("talk.mp4"), null, null, true, "en");

        assertThatThrownBy(() -> service.generate(request)).isInstanceOf(IllegalStateException.class);
        assertThat(runner.commands).isEmpty();
    }
}
