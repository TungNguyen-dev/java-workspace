package tungnn.tutor.java.tool.subtitle.core.engine;

import java.nio.file.Path;
import tungnn.tutor.java.tool.subtitle.core.TranscribeOptions;
import tungnn.tutor.java.tool.subtitle.core.Transcript;

public interface SpeechToTextEngine {

    Transcript transcribe(Path wavFile, TranscribeOptions options);
}
