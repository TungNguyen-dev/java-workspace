package tungnn.tutor.java.tool.subtitle.core.media;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class LanguageCodeUtils {

    private static final String UNDETERMINED = "und";

    private static final Map<String, String> ISO_639_2_BY_639_1 = Arrays.stream(Locale.getISOLanguages())
            .collect(Collectors.toUnmodifiableMap(
                    code -> code, code -> Locale.of(code).getISO3Language()));

    private LanguageCodeUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static String toIso6392(String code) {
        if (code == null) {
            return UNDETERMINED;
        }
        var normalized = code.strip().toLowerCase(Locale.ROOT);
        if (ISO_639_2_BY_639_1.containsValue(normalized)) {
            return normalized;
        }
        return ISO_639_2_BY_639_1.getOrDefault(normalized, UNDETERMINED);
    }
}
