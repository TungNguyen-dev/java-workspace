package tungnn.tutor.java.tool.subtitle.core.format;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;
import tungnn.tutor.java.tool.subtitle.core.Transcript;

public enum SubtitleFormat {
    SRT("srt", new SrtWriter()),
    VTT("vtt", new VttWriter());

    private final String extension;
    private final SubtitleWriter writer;

    SubtitleFormat(String extension, SubtitleWriter writer) {
        this.extension = extension;
        this.writer = writer;
    }

    public String extension() {
        return extension;
    }

    public String render(Transcript transcript) {
        return writer.render(transcript);
    }

    public void write(Transcript transcript, Path file) {
        try {
            Files.writeString(file, render(transcript), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SubtitleException("Failed to write " + file, e);
        }
    }
}
