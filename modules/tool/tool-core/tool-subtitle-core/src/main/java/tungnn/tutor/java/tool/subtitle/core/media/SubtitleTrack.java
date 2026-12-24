package tungnn.tutor.java.tool.subtitle.core.media;

import java.nio.file.Path;
import java.util.Objects;

public record SubtitleTrack(Path file, String language, String title) {

    public SubtitleTrack {
        Objects.requireNonNull(file, "file must not be null");
    }
}
