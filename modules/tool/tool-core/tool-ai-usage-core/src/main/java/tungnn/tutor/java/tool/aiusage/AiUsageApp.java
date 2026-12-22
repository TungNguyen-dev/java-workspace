package tungnn.tutor.java.tool.aiusage;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import tungnn.tutor.java.ai.config.source.LlmEnvConfig;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.spi.UsageContext;

public final class AiUsageApp {

    private static final String USAGE = """
        Usage:
          [--provider all|<id>] [--days n] [--format table|csv]

        Credentials come from the environment, then from llm.properties in the working directory.\
        """;

    private static final Set<String> OPTIONS = Set.of("provider", "days", "format");

    private AiUsageApp() {}

    public static void main(String[] args) {
        var lookup = LlmEnvConfig.of(Path.of("").toAbsolutePath()).lookup();
        var code = run(args, lookup, Clock.systemUTC(), UsageService.loadInstalled(), System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    static int run(
            String[] args,
            UnaryOperator<String> lookup,
            Clock clock,
            UsageService service,
            PrintStream out,
            PrintStream err) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            out.println(USAGE);
            out.println(AiUsageArgsUtils.configHint(service));
            return 0;
        }
        try {
            var options = parse(args);
            var format = options.getOrDefault("format", "table");
            if (!format.equals("table") && !format.equals("csv")) {
                throw new IllegalArgumentException("Unknown format '" + format + "'. Available: table, csv");
            }
            var providers = AiUsageArgsUtils.providers(options.get("provider"), service);
            var query = AiUsageArgsUtils.query(options.get("days"), clock);
            var context = new UsageContext(lookup, UsageContext.DEFAULT_TIMEOUT, clock);
            var report = service.fetch(query, context, providers);
            var rows = UsageRowUtils.toRows(report);
            if (format.equals("csv")) {
                printCsv(rows, out);
                // stdout stays pure CSV so it can be redirected into a file
                err.println(UsageRowUtils.summary(report));
            } else {
                printTable(rows, out);
                out.println();
                out.println(UsageRowUtils.summary(report));
            }
            return report.hasErrors() ? 1 : 0;
        } catch (IllegalArgumentException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }
    }

    private static Map<String, String> parse(String[] args) {
        var options = new HashMap<String, String>();
        for (int i = 0; i < args.length; i += 2) {
            var name = args[i].startsWith("--") ? args[i].substring(2) : "";
            if (!OPTIONS.contains(name)) {
                throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for " + args[i]);
            }
            options.put(name, args[i + 1]);
        }
        return options;
    }

    private static void printTable(List<Map<String, Object>> rows, PrintStream out) {
        var lines = new ArrayList<List<String>>();
        lines.add(UsageRowUtils.COLUMNS);
        rows.forEach(row -> lines.add(cells(row)));
        var widths = new int[UsageRowUtils.COLUMNS.size()];
        for (var line : lines) {
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(widths[i], line.get(i).length());
            }
        }
        for (var line : lines) {
            var text = new StringBuilder();
            for (int i = 0; i < widths.length; i++) {
                text.append(line.get(i))
                        .append(" ".repeat(widths[i] - line.get(i).length() + 2));
            }
            out.println(text.toString().stripTrailing());
        }
    }

    private static void printCsv(List<Map<String, Object>> rows, PrintStream out) {
        out.println(String.join(",", UsageRowUtils.COLUMNS));
        rows.forEach(row -> out.println(cells(row).stream().map(AiUsageApp::csv).collect(Collectors.joining(","))));
    }

    private static List<String> cells(Map<String, Object> row) {
        return UsageRowUtils.COLUMNS.stream()
                .map(column -> String.valueOf(row.get(column)).replaceAll("\\R", " "))
                .toList();
    }

    private static String csv(String value) {
        return value.contains(",") || value.contains("\"") ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }
}
