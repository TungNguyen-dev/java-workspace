package tungnn.tutor.java.tool.subtitle.service;

import java.nio.file.Path;
import java.util.Objects;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;

public record SubtitleRequest(Path video, Path outputDir, TranscribeOptions options, boolean mux) {

    public SubtitleRequest {
        Objects.requireNonNull(video, "video must not be null");
        video = video.toAbsolutePath().normalize();
        outputDir = outputDir == null
                ? video.getParent()
                : outputDir.toAbsolutePath().normalize();
        options = options == null ? new TranscribeOptions(null) : options;
    }
}
