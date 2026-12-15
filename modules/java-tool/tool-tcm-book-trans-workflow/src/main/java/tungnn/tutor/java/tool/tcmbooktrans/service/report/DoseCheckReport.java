package tungnn.tutor.java.tool.tcmbooktrans.service.report;

import tungnn.tutor.java.tool.tcmbooktrans.core.check.DoseCheckUtils;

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

    public int mismatches() {
        return result == null ? 0 : result.mismatches().size();
    }

    public String render() {
        return result == null ? note + "\n" : DoseCheckUtils.render(result);
    }
}
