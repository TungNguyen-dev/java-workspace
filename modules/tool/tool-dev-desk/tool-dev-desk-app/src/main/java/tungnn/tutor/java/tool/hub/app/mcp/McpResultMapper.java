package tungnn.tutor.java.tool.hub.app.mcp;

import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import java.util.List;
import tungnn.tutor.java.tool.hub.core.job.Job;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

public final class McpResultMapper {
    public static final String JOB_TOOL = "dev-desk-job";

    private McpResultMapper() {}

    public static CallToolResult of(Job job) {
        return switch (job.status()) {
            case SUCCEEDED -> text(render(job.result()), false);
            case FAILED, CANCELLED -> text(job.error() == null ? "Tool failed" : job.error(), true);
            case RUNNING -> text(running(job), false);
        };
    }

    public static CallToolResult text(String text, boolean error) {
        return CallToolResult.builder().addTextContent(text).isError(error).build();
    }

    private static String running(Job job) {
        String base = "Job %s is still running (%s).".formatted(job.id(), elapsed(job.elapsedMs()));
        String awaiting = job.awaitingMessage();
        if (awaiting != null) {
            return base + " The tool is waiting: " + awaiting + " Call " + JOB_TOOL + " with jobId=" + job.id()
                    + " and action=continue once that is done, or action=cancel to stop.";
        }
        return base + " Call " + JOB_TOOL + " with jobId=" + job.id() + " and action=status to wait for the result.";
    }

    private static String elapsed(long ms) {
        return ms < 1000 ? ms + " ms" : ms / 1000 + " s";
    }

    static String render(ResultView view) {
        StringBuilder out = new StringBuilder();
        switch (view.kind()) {
            case EMPTY -> {}
            case TEXT, JSON -> out.append(view.text());
            case TABLE -> out.append(table(view.columns(), view.rows()));
            case FILE ->
                out.append("File written: ")
                        .append(view.downloadToken())
                        .append(" (")
                        .append(view.sizeLabel())
                        .append(')');
        }
        if (view.message() != null && !view.message().isBlank()) {
            if (!out.isEmpty()) out.append("\n\n");
            out.append(view.message());
        }
        if (Boolean.TRUE.equals(view.partial())) {
            if (!out.isEmpty()) out.append("\n\n");
            out.append("Note: the result is partial, the tool did not finish everything.");
        }
        return out.isEmpty() ? "Done (" + view.elapsedLabel() + ")" : out.toString();
    }

    private static String table(List<String> columns, List<List<String>> rows) {
        StringBuilder out = new StringBuilder();
        out.append(row(columns)).append('\n');
        out.append("| ")
                .append(String.join(" | ", columns.stream().map(c -> "---").toList()))
                .append(" |");
        for (List<String> row : rows) out.append('\n').append(row(row));
        return out.toString();
    }

    private static String row(List<String> cells) {
        return "| "
                + String.join(
                        " | ",
                        cells.stream()
                                .map(c ->
                                        c.replace("|", "\\|").replace("\r", "").replace("\n", " "))
                                .toList())
                + " |";
    }
}
