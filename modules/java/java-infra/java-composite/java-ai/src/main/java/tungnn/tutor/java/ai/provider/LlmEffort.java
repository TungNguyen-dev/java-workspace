package tungnn.tutor.java.ai.provider;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum LlmEffort {
    LOW,
    MEDIUM,
    HIGH,
    XHIGH,
    MAX;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static LlmEffort of(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        var wanted = value.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(e -> e.key().equals(wanted))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException("Unknown effort '" + value + "', expected one of " + keys()));
    }

    public static List<String> keys() {
        return Arrays.stream(values()).map(LlmEffort::key).toList();
    }
}
