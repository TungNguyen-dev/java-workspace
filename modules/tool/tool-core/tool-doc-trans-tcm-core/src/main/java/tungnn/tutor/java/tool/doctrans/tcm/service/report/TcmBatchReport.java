package tungnn.tutor.java.tool.doctrans.tcm.service.report;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GateResult;

public record TcmBatchReport(Path batchDir, List<Item> items, List<Path> notRun, String llmTotal) {

    public static final String FILE_NAME = "batch-report.md";

    public TcmBatchReport {
        items = List.copyOf(items);
        notRun = List.copyOf(notRun);
    }

    private static String status(Item item) {
        return switch (item) {
            case Succeeded done -> done.needsReview() ? "WARNING" : "OK";
            case Failed failed -> "FAILED";
        };
    }

    private static String details(Item item) {
        return switch (item) {
            case Succeeded done -> notes(done.report());
            case Failed failed -> failed.error();
        };
    }

    private static String notes(TcmRunReport report) {
        var notes = new ArrayList<String>();
        report.warnings().stream().map(GateResult::render).forEach(notes::add);
        if (report.failedSections() > 0) {
            notes.add("sections kept as the original: " + report.failedSections());
        }
        if (!report.translationWarnings().isEmpty()) {
            notes.add("translation warnings: " + report.translationWarnings().size());
        }
        notes.addAll(report.skippedRefineSteps());
        if (!report.suspects().isEmpty()) {
            notes.add("passages to verify: " + report.suspects().size());
        }
        return String.join("; ", notes);
    }

    private static String cell(String text) {
        return text.replaceAll("\\s+", " ").replace("|", "\\|");
    }

    public List<Succeeded> succeeded() {
        return items.stream()
                .filter(Succeeded.class::isInstance)
                .map(Succeeded.class::cast)
                .toList();
    }

    public List<Failed> failures() {
        return items.stream()
                .filter(Failed.class::isInstance)
                .map(Failed.class::cast)
                .toList();
    }

    public boolean hasWarnings() {
        return succeeded().stream().anyMatch(Succeeded::needsReview);
    }

    public String render() {
        var sb = new StringBuilder("# Batch translation report\n\n");
        sb.append("- Files: ")
                .append(items.size() + notRun.size())
                .append(", succeeded: ")
                .append(succeeded().size())
                .append(", failed: ")
                .append(failures().size())
                .append('\n');
        if (!notRun.isEmpty()) {
            sb.append("- Not run (the batch stopped early): ")
                    .append(notRun.stream()
                            .map(source -> source.getFileName().toString())
                            .collect(Collectors.joining(", ")))
                    .append('\n');
        }
        sb.append("- Batch folder: ").append(batchDir).append("\n\n");
        sb.append("| # | File | Status | Details | Run folder |\n");
        sb.append("|---|---|---|---|---|\n");
        for (var i = 0; i < items.size(); i++) {
            var item = items.get(i);
            sb.append("| ")
                    .append(i + 1)
                    .append(" | ")
                    .append(cell(item.source().getFileName().toString()))
                    .append(" | ")
                    .append(status(item))
                    .append(" | ")
                    .append(cell(details(item)))
                    .append(" | ")
                    .append(cell(batchDir.relativize(item.runDir()).toString()))
                    .append(" |\n");
        }
        var usage = usageLines();
        if (!usage.isEmpty()) {
            sb.append("\n## LLM usage\n\n");
            usage.forEach(line -> sb.append("- ").append(line).append('\n'));
        }
        return sb.toString();
    }

    private List<String> usageLines() {
        var lines = new ArrayList<String>();
        for (var i = 0; i < items.size(); i++) {
            var item = items.get(i);
            if (item.llmTotal() != null) {
                lines.add("#%d %s: %s".formatted(i + 1, item.source().getFileName(), item.llmTotal()));
            }
        }
        if (llmTotal != null) {
            lines.add("All files: " + llmTotal);
        }
        return lines;
    }

    public sealed interface Item {
        Path source();

        Path runDir();

        String llmTotal();
    }

    public record Succeeded(Path source, TcmRunReport report) implements Item {
        @Override
        public Path runDir() {
            return report.runDir();
        }

        @Override
        public String llmTotal() {
            return report.llmTotal();
        }

        public boolean needsReview() {
            return !report.warnings().isEmpty()
                    || report.failedSections() > 0
                    || !report.translationWarnings().isEmpty()
                    || report.skippedRefineSteps().stream()
                            .anyMatch(step -> !TcmRunReport.CLAUDE_POLISH_SKIP.equals(step));
        }
    }

    public record Failed(Path source, Path runDir, String error, String report, String llmTotal) implements Item {
        public String sourceBaseName() {
            return SourceMarkdownUtils.baseName(source);
        }
    }
}
