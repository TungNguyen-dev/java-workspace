package tungnn.tutor.java.tool.tcmbooktrans.service.report;

import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.check.DoseCheckUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.PipelineState;

public record DoseCheckReport(DoseCheckUtils.Result result, String note) {

    public static DoseCheckReport of(DoseCheckUtils.Result result) {
        return new DoseCheckReport(result, null);
    }

    public static DoseCheckReport notRun(String reason) {
        return new DoseCheckReport(null, "Not run: " + reason);
    }

    public static DoseCheckReport failed(String reason) {
        return new DoseCheckReport(null, "Could not run: " + reason);
    }

    public static DoseCheckReport from(LanguageCode target, PipelineState state, String failure) {
        if (failure != null) {
            return DoseCheckReport.notRun("the run failed");
        }
        if (target == LanguageCode.ZH) {
            return DoseCheckReport.notRun("the target language is Chinese");
        }
        if (state.sourceForCheck() == null) {
            return DoseCheckReport.notRun("no source text to compare with in this run");
        }
        try {
            return DoseCheckReport.of(DoseCheckUtils.compare(state.sourceForCheck(), state.document()));
        } catch (RuntimeException e) {
            return DoseCheckReport.failed(ErrorUtils.describe(e));
        }
    }

    public int mismatches() {
        return result == null ? 0 : result.mismatches().size();
    }

    public String render() {
        return result == null ? note + "\n" : DoseCheckUtils.render(result);
    }
}
