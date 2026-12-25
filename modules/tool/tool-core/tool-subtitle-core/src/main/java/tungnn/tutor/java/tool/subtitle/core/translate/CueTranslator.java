package tungnn.tutor.java.tool.subtitle.core.translate;

import tungnn.tutor.java.tool.subtitle.core.Transcript;

public interface CueTranslator {

    // the result has the same number of cues with the same timestamps, in the same order
    Transcript translate(Transcript source, String targetLanguage);
}
