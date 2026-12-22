package tungnn.tutor.java.tool.aihistory.summary;

import java.util.List;
import java.util.function.Consumer;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.foundation.io.resource.ResourceUtils;
import tungnn.tutor.java.tool.aihistory.core.model.WorkBlock;

public final class BlockSummarizer {

    private static final String PROMPT_RESOURCE = "prompts/summarize-work-block.md";
    private static final int MAX_FILES = 30;
    private static final int MAX_SUMMARY_LENGTH = 300;

    private final TextChat chat;
    private final Consumer<String> warnings;
    private final String system = ResourceUtils.getResourceAsString(PROMPT_RESOURCE);

    public BlockSummarizer(TextChat chat, Consumer<String> warnings) {
        this.chat = chat;
        this.warnings = warnings;
    }

    public List<WorkBlock> summarize(List<WorkBlock> blocks) {
        return blocks.stream().map(this::summarize).toList();
    }

    private WorkBlock summarize(WorkBlock block) {
        try {
            var reply = chat.chat(system, describe(block));
            if (reply == null || reply.isBlank()) {
                warnings.accept("Empty summary for " + block.project());
                return block;
            }
            var line = reply.replaceAll("\\s+", " ").strip();
            return block.withSummary(
                    line.length() <= MAX_SUMMARY_LENGTH ? line : line.substring(0, MAX_SUMMARY_LENGTH) + "…");
        } catch (RuntimeException e) {
            // one failed call must not lose the report of every other block
            warnings.accept("Cannot summarize " + block.project() + ": " + e.getMessage());
            return block;
        }
    }

    private static String describe(WorkBlock block) {
        var text = new StringBuilder()
                .append("Tool: ")
                .append(block.tool().cliName())
                .append('\n')
                .append("Project: ")
                .append(block.project())
                .append('\n');
        if (block.branch() != null) {
            text.append("Branch: ").append(block.branch()).append('\n');
        }
        text.append("Prompts (").append(block.promptCount()).append(" in total):\n");
        block.prompts().forEach(prompt -> text.append("- ").append(prompt).append('\n'));
        text.append("Edited files (").append(block.files().size()).append(" in total):\n");
        block.files().stream()
                .limit(MAX_FILES)
                .forEach(file -> text.append("- ").append(file).append('\n'));
        return text.toString();
    }
}
