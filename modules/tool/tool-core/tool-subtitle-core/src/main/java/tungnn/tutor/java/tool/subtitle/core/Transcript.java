package tungnn.tutor.java.tool.subtitle.core;

import java.util.List;
import java.util.regex.Pattern;

public record Transcript(String language, List<Cue> cues) {

    private static final Pattern LANGUAGE = Pattern.compile("[A-Za-z]{2,3}");

    public Transcript {
        // the language becomes part of the output file names, so nothing but a plain code may pass
        language = language != null && LANGUAGE.matcher(language).matches() ? language : "und";
        cues = List.copyOf(cues);
    }
}
