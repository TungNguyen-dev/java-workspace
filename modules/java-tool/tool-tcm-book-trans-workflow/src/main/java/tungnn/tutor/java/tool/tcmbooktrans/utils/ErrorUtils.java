package tungnn.tutor.java.tool.tcmbooktrans.utils;

import java.util.ArrayList;

public final class ErrorUtils {

    private static final int MAX_CAUSES = 5;

    private ErrorUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static String describe(Throwable error) {
        var parts = new ArrayList<String>();
        for (Throwable t = error; t != null && parts.size() < MAX_CAUSES; t = t.getCause() == t ? null : t.getCause()) {
            var text = t.getMessage() == null || t.getMessage().isBlank()
                    ? t.getClass().getSimpleName()
                    : t.getMessage();
            if (parts.isEmpty() || !parts.getLast().equals(text)) {
                parts.add(text);
            }
        }
        return String.join(" <- caused by: ", parts);
    }
}
