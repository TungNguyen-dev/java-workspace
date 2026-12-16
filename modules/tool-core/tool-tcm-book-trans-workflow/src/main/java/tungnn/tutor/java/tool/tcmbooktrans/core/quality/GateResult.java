package tungnn.tutor.java.tool.tcmbooktrans.core.quality;

import java.util.List;

public record GateResult(String stage, List<String> problems, List<String> metrics, boolean blocking) {

    public GateResult {
        problems = List.copyOf(problems);
        metrics = List.copyOf(metrics);
    }

    public GateResult(String stage, List<String> problems, List<String> metrics) {
        this(stage, problems, metrics, true);
    }

    public boolean passed() {
        return problems.isEmpty();
    }

    public boolean warning() {
        return !passed() && !blocking;
    }

    public GateResult asWarning() {
        return new GateResult(stage, problems, metrics, false);
    }

    public String render() {
        var label = passed() ? "PASS " : warning() ? "WARN " : "FAIL ";
        var sb = new StringBuilder(label).append(stage);
        if (!problems.isEmpty()) {
            sb.append(": ").append(String.join("; ", problems));
        }
        if (!metrics.isEmpty()) {
            sb.append(" (").append(String.join(", ", metrics)).append(')');
        }
        return sb.toString();
    }
}
