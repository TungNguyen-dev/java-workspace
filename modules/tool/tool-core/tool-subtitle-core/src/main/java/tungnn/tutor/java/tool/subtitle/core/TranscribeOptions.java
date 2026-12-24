package tungnn.tutor.java.tool.subtitle.core;

import java.util.Locale;

public record TranscribeOptions(String language) {

    public static final String AUTO = "auto";

    public TranscribeOptions {
        if (language != null) {
            language = language.strip().toLowerCase(Locale.ROOT);
            if (language.isEmpty() || language.equals(AUTO)) {
                language = null;
            } else if (!language.matches("[a-z]{2,3}")) {
                throw new IllegalArgumentException("Invalid language code: " + language);
            }
        }
    }

    public String languageOrAuto() {
        return language == null ? AUTO : language;
    }
}
