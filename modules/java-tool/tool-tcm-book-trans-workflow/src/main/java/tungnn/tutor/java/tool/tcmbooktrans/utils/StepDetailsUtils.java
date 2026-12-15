package tungnn.tutor.java.tool.tcmbooktrans.utils;

import java.util.List;

public final class StepDetailsUtils {

    private StepDetailsUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static void skippedSince(List<String> skipped, int from, List<String> details) {
        skipped.subList(from, skipped.size()).forEach(s -> details.add("Skipped: " + s));
    }
}
