package tungnn.tutor.java.tool.subtitle.core.media;

import java.nio.file.Path;
import tungnn.tutor.java.tool.subtitle.core.SubtitleException;

public class NoAudioStreamException extends SubtitleException {

    public NoAudioStreamException(Path video) {
        super("No audio stream in " + video);
    }
}
