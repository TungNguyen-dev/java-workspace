package tungnn.tutor.java.ai.advisor.cache;

import java.util.Locale;

public enum CacheMode {
    ON,
    OFF,
    REFRESH;

    public boolean reads() {
        return this == ON;
    }

    public boolean writes() {
        return this != OFF;
    }

    public static CacheMode parse(String text) {
        try {
            return valueOf(text.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown cache mode '" + text + "', expected on, off or refresh", e);
        }
    }
}
