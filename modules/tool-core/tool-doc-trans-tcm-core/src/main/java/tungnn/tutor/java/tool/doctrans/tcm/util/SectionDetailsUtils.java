package tungnn.tutor.java.tool.doctrans.tcm.util;

import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;

public final class SectionDetailsUtils {

    private SectionDetailsUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static List<String> describe(TranslationStats stats) {
        var details = new ArrayList<String>();
        details.add("Sections processed by the LLM: "
                + stats.translated()
                + ", failed (kept as before): "
                + stats.failed());
        if (stats.firstError() != null) {
            details.add("First error: " + stats.firstError());
        }
        stats.warnings().forEach(w -> details.add("Warning: " + w));
        return details;
    }
}
