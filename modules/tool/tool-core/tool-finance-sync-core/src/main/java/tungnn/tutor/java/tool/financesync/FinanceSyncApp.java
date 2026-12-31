package tungnn.tutor.java.tool.financesync;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.tool.financesync.config.FinanceConfig;

public final class FinanceSyncApp {

    private static final String USAGE =
            "Usage: sync [--config path] [--source id]... [--dry-run] | note [--config path] [--date yyyy-MM-dd]";

    private static final ArgsSpec SPEC = ArgsSpec.ofCommands(Map.of(
            "sync",
            ArgsSpec.builder()
                    .value("config", "source")
                    .flag("dry-run")
                    .noPositionals()
                    .build(),
            "note",
            ArgsSpec.builder().value("config", "date").noPositionals().build()));

    private FinanceSyncApp() {}

    public static void main(String[] args) {
        Options options;
        try {
            options = parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(2);
            return;
        }
        var app = FinanceSyncAssembler.assemble(FinanceConfig.load(options.config()), System.getenv());
        if ("note".equals(options.command())) {
            System.out.println("Daily note: " + app.notes().write(options.date()));
            return;
        }
        var report = app.sync().sync(options.sources(), options.dryRun());
        System.out.println(report);
        if (!options.dryRun()) {
            report.writtenDates()
                    .forEach(day ->
                            System.out.println("Daily note: " + app.notes().write(day)));
        }
        if (report.failed() > 0) {
            System.exit(1);
        }
    }

    static Options parse(String[] args) {
        var parsed = ArgsUtils.parse(args, SPEC);
        var sync = "sync".equals(parsed.command());
        return new Options(
                parsed.command(),
                Path.of(parsed.value("config", "storage/finance/finance-config.json")),
                sync ? Set.copyOf(parsed.values("source")) : Set.of(),
                sync && parsed.flag("dry-run"),
                sync ? LocalDate.now() : date(parsed.value("date")));
    }

    private static LocalDate date(String value) {
        try {
            return value == null ? LocalDate.now() : LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date for --date: " + value + " (use yyyy-MM-dd)", e);
        }
    }

    record Options(String command, Path config, Set<String> sources, boolean dryRun, LocalDate date) {}
}
