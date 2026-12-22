package tungnn.tutor.java.tool.citationcheck;

import java.nio.file.Files;
import java.nio.file.Path;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;
import tungnn.tutor.java.tool.citationcheck.report.CitationReportXlsxUtils;

public class CitationCheckApp {

    private static final String USAGE = "Usage: CitationCheckApp <file> [--out report.xlsx] [--offline]";

    static void main(String[] args) throws Exception {
        Path file = null;
        Path out = null;
        var online = true;
        for (var i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--out" -> {
                    if (++i >= args.length) {
                        fail("Missing value for --out");
                    }
                    out = Path.of(args[i]);
                }
                case "--offline" -> online = false;
                default -> file = Path.of(args[i]);
            }
        }
        if (file == null) {
            fail("Missing input file");
        }
        var target = out != null ? out : file.resolveSibling(file.getFileName() + ".citations.xlsx");
        var report =
                CitationCheckService.create().check(file.getFileName().toString(), Files.readAllBytes(file), online);
        Files.write(target, CitationReportXlsxUtils.write(report));
        System.out.printf(
                "%d references, %d citations, OK %d / NG %d / UNVERIFIED %d, %d internal issues%nSaved %s%n",
                report.references().size(),
                report.occurrences().size(),
                report.count(VerifyStatus.OK),
                report.count(VerifyStatus.NG),
                report.count(VerifyStatus.UNVERIFIED),
                report.issues().size(),
                target);
    }

    private static void fail(String message) {
        System.err.println(message);
        System.err.println(USAGE);
        System.exit(1);
    }
}
