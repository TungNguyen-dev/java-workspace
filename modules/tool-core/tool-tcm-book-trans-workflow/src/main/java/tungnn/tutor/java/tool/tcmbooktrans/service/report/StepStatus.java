package tungnn.tutor.java.tool.tcmbooktrans.service.report;

public enum StepStatus {
    DONE("done"),
    WARNING("done with warnings"),
    FAILED("failed"),
    SKIPPED("skipped"),
    NOT_SELECTED("not selected"),
    NOT_RUN("not run (the run stopped earlier)");

    private final String text;

    StepStatus(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }
}
