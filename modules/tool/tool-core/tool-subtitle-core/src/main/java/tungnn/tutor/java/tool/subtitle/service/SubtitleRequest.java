package tungnn.tutor.java.tool.subtitle.service;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.media.LanguageCodeUtils;

public record SubtitleRequest(Path video, Path outputDir, TranscribeOptions options, boolean mux, String translateTo) {

    public static final String DEFAULT_TRANSLATE_TO = "vi";

    public SubtitleRequest {
        Objects.requireNonNull(video, "video must not be null");
        video = video.toAbsolutePath().normalize();
        outputDir = outputDir == null
                ? video.getParent()
                : outputDir.toAbsolutePath().normalize();
        options = options == null ? new TranscribeOptions(null) : options;
        translateTo = translateTo == null || translateTo.isBlank()
                ? null
                : translateTo.strip().toLowerCase(Locale.ROOT);
        if (translateTo != null
                && (translateTo.length() != 2
                        || LanguageCodeUtils.toIso6392(translateTo).equals("und"))) {
            throw new IllegalArgumentException("Invalid target language code: " + translateTo);
        }
    }

    public SubtitleRequest(Path video, Path outputDir, TranscribeOptions options, boolean mux) {
        this(video, outputDir, options, mux, null);
    }
}
