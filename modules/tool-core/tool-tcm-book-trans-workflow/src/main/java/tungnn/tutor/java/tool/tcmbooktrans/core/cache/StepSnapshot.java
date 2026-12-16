package tungnn.tutor.java.tool.tcmbooktrans.core.cache;

import java.util.List;
import tungnn.tutor.java.tool.textcorrection.CorrectionFix;

public record StepSnapshot(int successfulSections, List<CorrectionFix> fixes) {

    public static final StepSnapshot EMPTY = new StepSnapshot(0, List.of());
}
