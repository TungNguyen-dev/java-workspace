package tungnn.tutor.java.tool.doctrans.core;

import java.time.Instant;
import tungnn.tutor.java.foundation.io.filesystem.FileNameUtils;

public final class TranslationOutputNameUtils {

    private TranslationOutputNameUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static String translatedFileName(String originalName, LanguageCode target, Instant at) {
        return FileNameUtils.appendFilenameSuffix(
                originalName, "_" + target.countryCode().toUpperCase() + "_" + at.getEpochSecond());
    }
}
