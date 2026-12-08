package tungnn.tutor.java.tool.aihistory.render;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import tungnn.tutor.java.tool.aihistory.core.model.WorkBlock;

public final class MarkdownRenderer {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int MAX_FILES = 8;

    private final ZoneId zone;

    public MarkdownRenderer(ZoneId zone) {
        this.zone = zone;
    }

    public String render(List<WorkBlock> blocks) {
        if (blocks.isEmpty()) {
            return "No AI tool activity in this time window.";
        }
        var text = new StringBuilder();
        LocalDate day = null;
        for (var block : blocks) {
            var start = block.start().atZone(zone);
            if (!start.toLocalDate().equals(day)) {
                day = start.toLocalDate();
                text.append(text.isEmpty() ? "" : "\n")
                        .append("## ")
                        .append(day)
                        .append('\n');
            }
            text.append("- ")
                    .append(TIME.format(start))
                    .append('–')
                    .append(TIME.format(block.end().atZone(zone)))
                    .append(" · ")
                    .append(block.tool().cliName())
                    .append(" · ")
                    .append(block.project());
            if (block.branch() != null) {
                text.append(" (").append(block.branch()).append(')');
            }
            text.append(" — ").append(headline(block)).append('\n');
            if (!block.files().isEmpty()) {
                text.append("  - files: ")
                        .append(String.join(
                                ", ", block.files().stream().limit(MAX_FILES).toList()));
                if (block.files().size() > MAX_FILES) {
                    text.append(" (+").append(block.files().size() - MAX_FILES).append(" more)");
                }
                text.append('\n');
            }
        }
        return text.toString().stripTrailing();
    }

    private static String headline(WorkBlock block) {
        if (block.summary() != null) {
            return block.summary();
        }
        if (block.prompts().isEmpty()) {
            return block.files().size() + " file(s) edited";
        }
        return block.prompts().getFirst() + " [" + block.promptCount() + " prompt(s)]";
    }
}
