package tungnn.tutor.java.tool.citationcheck;

import java.nio.file.Files;
import java.nio.file.Path;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;
import tungnn.tutor.java.tool.citationcheck.report.CitationReportXlsxUtils;

public class CitationCheckApp {

    private static final String USAGE = "Usage: CitationCheckApp <file> [--out report.xlsx] [--offline]";
    private static final ArgsSpec SPEC =
            ArgsSpec.builder().value("out").flag("offline").build();

    static void main(String[] args) throws Exception {
        Options options;
        try {
            options = parse(args);
        } catch (IllegalArgumentException e) {
            fail(e.getMessage());
            return;
        }
        var file = options.file();
        var out = options.out();
        var target = out != null ? out : file.resolveSibling(file.getFileName() + ".citations.xlsx");
        var report = CitationCheckService.create()
                .check(file.getFileName().toString(), Files.readAllBytes(file), options.online());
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

    static Options parse(String[] args) {
        var parsed = ArgsUtils.parse(args, SPEC);
        if (parsed.positionals().isEmpty()) {
            throw new IllegalArgumentException("Missing input file");
        }
        var out = parsed.value("out");
        return new Options(
                Path.of(parsed.positionals().getLast()), out == null ? null : Path.of(out), !parsed.flag("offline"));
    }

    record Options(Path file, Path out, boolean online) {}

    private static void fail(String message) {
        System.err.println(message);
        System.err.println(USAGE);
        System.exit(1);
    }
}
