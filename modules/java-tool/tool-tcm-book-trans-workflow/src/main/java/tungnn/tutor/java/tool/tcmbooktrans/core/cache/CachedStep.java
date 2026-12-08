package tungnn.tutor.java.tool.tcmbooktrans.core.cache;

import java.util.List;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.textcorrection.CorrectionFix;

public record CachedStep(
        List<CachedBlock> blocks,
        GateResult gate,
        List<String> details,
        List<String> skipped,
        int successfulSections,
        List<CorrectionFix> fixes) {

    public CachedStep {
        details = details == null ? List.of() : List.copyOf(details);
        skipped = skipped == null ? List.of() : List.copyOf(skipped);
        fixes = fixes == null ? List.of() : List.copyOf(fixes);
    }
}
