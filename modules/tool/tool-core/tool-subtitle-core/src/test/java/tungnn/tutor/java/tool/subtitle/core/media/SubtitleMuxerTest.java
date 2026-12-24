package tungnn.tutor.java.tool.subtitle.core.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tungnn.tutor.java.tool.subtitle.FakeCommandRunner;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.format.SubtitleFormat;

class SubtitleMuxerTest {

    @TempDir
    Path dir;

    private final FakeCommandRunner runner = new FakeCommandRunner();
    private final SubtitleMuxer muxer = new SubtitleMuxer("ffmpeg", "ffprobe", Duration.ofMinutes(1), runner);

    @ParameterizedTest
    @CsvSource({"mp4,mov_text,SRT", "M4V,mov_text,SRT", "mov,mov_text,SRT", "mkv,srt,SRT", "webm,webvtt,VTT"})
    void picksCodecByContainer(String extension, String codec, SubtitleFormat format) {
        var video = dir.resolve("a." + extension);
        var track = new SubtitleTrack(dir.resolve("a.srt"), "vi", "Vietnamese");

        muxer.mux(video, List.of(track), dir.resolve("a.subtitled." + extension));

        assertThat(runner.command("ffmpeg")).containsSubsequence("-c", "copy", "-c:s:0", codec);
        assertThat(muxer.inputFormat(video)).isEqualTo(format);
    }

    @Test
    void addsTracksAfterExistingSubtitleStreams() {
        runner.subtitleStreams = "2\n3\n";
        var video = dir.resolve("a.mkv");
        var first = new SubtitleTrack(dir.resolve("a.vi.srt"), "vi", "Vietnamese");
        var second = new SubtitleTrack(dir.resolve("a.xx.srt"), "xx", null);
        var output = dir.resolve("b.mkv");

        muxer.mux(video, List.of(first, second), output);

        assertThat(runner.command("ffmpeg"))
                .containsExactly(
                        "ffmpeg",
                        "-y",
                        "-i",
                        video.toString(),
                        "-i",
                        first.file().toString(),
                        "-i",
                        second.file().toString(),
                        "-map",
                        "0",
                        "-map",
                        "1:0",
                        "-map",
                        "2:0",
                        "-c",
                        "copy",
                        "-c:s:2",
                        "srt",
                        "-metadata:s:s:2",
                        "language=vie",
                        "-metadata:s:s:2",
                        "title=Vietnamese",
                        "-c:s:3",
                        "srt",
                        "-metadata:s:s:3",
                        "language=und",
                        output.toString());
    }

    @Test
    void refusesToOverwriteTheInput() throws IOException {
        var video = Files.writeString(dir.resolve("a.mp4"), "video");
        var link = Files.createLink(dir.resolve("link.mp4"), video);
        var tracks = List.of(new SubtitleTrack(dir.resolve("a.srt"), "vi", null));

        for (var output : List.of(video, dir.resolve("./a.mp4"), link)) {
            assertThatThrownBy(() -> muxer.mux(video, tracks, output))
                    .isInstanceOf(SubtitleException.class)
                    .hasMessageContaining("must differ");
        }
        assertThat(runner.commands).isEmpty();
    }

    @Test
    void rejectsUnsupportedContainer() {
        var tracks = List.of(new SubtitleTrack(dir.resolve("a.srt"), "vi", null));

        assertThatThrownBy(() -> muxer.mux(dir.resolve("a.avi"), tracks, dir.resolve("b.avi")))
                .isInstanceOf(SubtitleException.class)
                .hasMessageContaining("Unsupported container");
        assertThatThrownBy(() -> muxer.inputFormat(dir.resolve("mp4"))).isInstanceOf(SubtitleException.class);
    }

    @Test
    void mapsLanguageCodes() {
        assertThat(LanguageCodeUtils.toIso6392("en")).isEqualTo("eng");
        assertThat(LanguageCodeUtils.toIso6392("VI")).isEqualTo("vie");
        assertThat(LanguageCodeUtils.toIso6392("eng")).isEqualTo("eng");
        assertThat(LanguageCodeUtils.toIso6392("zz")).isEqualTo("und");
        assertThat(LanguageCodeUtils.toIso6392(null)).isEqualTo("und");
    }
}
