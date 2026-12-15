package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.nio.file.Path;
import tungnn.tutor.java.tool.tcmbooktrans.utils.ErrorUtils;

public class TcmBookRunException extends RuntimeException {

    private final Path runDir;
    private final String report;

    public TcmBookRunException(Throwable cause, Path runDir, String report) {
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
