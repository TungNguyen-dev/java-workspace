package tungnn.tutor.java.tool.doctrans.core;

import java.util.ArrayList;
import java.util.List;

public record TranslationStats(int translated, int failed, int fromMemory, String firstError, List<String> warnings) {

    public static final TranslationStats NONE = new TranslationStats(0, 0, 0, null, List.of());

    public TranslationStats {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public TranslationStats merge(TranslationStats other) {
        var merged = new ArrayList<>(warnings);
        merged.addAll(other.warnings);
        return new TranslationStats(
                translated + other.translated,
                failed + other.failed,
                fromMemory + other.fromMemory,
                firstError != null ? firstError : other.firstError,
                merged);
    }
}
