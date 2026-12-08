package tungnn.tutor.java.tool.textcorrection;

import java.util.List;

public final class CorrectionReportUtils {

    private CorrectionReportUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static String render(List<CorrectionFix> fixes) {
        var report = new StringBuilder("# Corrections\n\n");
        report.append("Blocks changed: ").append(fixes.size()).append('\n');
        for (var fix : fixes) {
            report.append("\n## Block ")
                    .append(fix.blockIndex() + 1)
                    .append("\n\n- Before: ")
                    .append(singleLine(fix.before()))
                    .append("\n- After: ")
                    .append(singleLine(fix.after()))
                    .append('\n');
        }
        return report.toString();
    }

    private static String singleLine(String text) {
        return text.replaceAll("\\R+", " ");
    }
}
