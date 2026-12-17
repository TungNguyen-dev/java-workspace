package tungnn.tutor.java.tool.doctrans.tcm.service.report;

import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.DoseCheckUtils;
import tungnn.tutor.java.tool.doctrans.tcm.step.PipelineState;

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
        if (state.doseCheck() != null) {
            return DoseCheckReport.of(state.doseCheck());
        }
        if (state.doseCheckError() != null) {
            return DoseCheckReport.failed(state.doseCheckError());
        }
        if (failure != null) {
            return DoseCheckReport.notRun("the run failed");
        }
        if (target == LanguageCode.ZH) {
            return DoseCheckReport.notRun("the target language is Chinese");
        }
        return DoseCheckReport.notRun("no source text to compare with in this run");
    }

    public int mismatches() {
        return result == null ? 0 : result.mismatches().size();
    }

    public String render() {
        return result == null ? note + "\n" : DoseCheckUtils.render(result);
    }
}
