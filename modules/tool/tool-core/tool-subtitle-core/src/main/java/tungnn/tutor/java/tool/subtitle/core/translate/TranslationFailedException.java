package tungnn.tutor.java.tool.subtitle.core.translate;

import java.nio.file.Path;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;

public class TranslationFailedException extends SubtitleException {

    private final transient Path originalSrt;
    private final transient Path originalVtt;

    public TranslationFailedException(SubtitleException cause, Path originalSrt, Path originalVtt) {
        super(cause.getMessage() + " (the original subtitles were kept, see " + originalSrt + ")", cause);
        this.originalSrt = originalSrt;
        this.originalVtt = originalVtt;
    }

    public Path originalSrt() {
        return originalSrt;
    }

    public Path originalVtt() {
        return originalVtt;
    }
}
