package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.nio.file.Path;
import tungnn.tutor.java.tool.doctrans.tcm.util.ErrorUtils;

public class TcmRunException extends RuntimeException {

    private final Path runDir;
    private final String report;

    public TcmRunException(Throwable cause, Path runDir, String report) {
        super("Run failed: %s; see %s".formatted(ErrorUtils.describe(cause), runDir.resolve("report.md")), cause);
        this.runDir = runDir;
        this.report = report;
    }

    public Path runDir() {
        return runDir;
    }

    public String report() {
        return report;
    }
}
