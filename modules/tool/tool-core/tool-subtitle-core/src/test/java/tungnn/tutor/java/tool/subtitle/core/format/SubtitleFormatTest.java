package tungnn.tutor.java.tool.subtitle.core.format;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.subtitle.core.Cue;
import tungnn.tutor.java.tool.subtitle.core.Transcript;

class SubtitleFormatTest {

    @TempDir
    Path dir;

    private final Transcript transcript = new Transcript(
            "vi",
            List.of(
                    new Cue(Duration.ZERO, Duration.ofMillis(1500), "Xin chào"),
                    new Cue(Duration.ofMillis(3661001), Duration.ofMillis(3662050), "a < b\n\n& c")));

    @Test
    void writesSrt() throws IOException {
        var file = dir.resolve("a.srt");

        SubtitleFormat.SRT.write(transcript, file);

        assertThat(Files.readString(file, StandardCharsets.UTF_8))
                .isEqualTo("1\n00:00:00,000 --> 00:00:01,500\nXin chào\n\n"
                        + "2\n01:01:01,001 --> 01:01:02,050\na < b\n& c\n\n");
    }

    @Test
    void writesVtt() {
        assertThat(SubtitleFormat.VTT.render(transcript))
                .isEqualTo("WEBVTT\n\n00:00:00.000 --> 00:00:01.500\nXin chào\n\n"
                        + "01:01:01.001 --> 01:01:02.050\na &lt; b\n&amp; c\n\n");
    }
}
