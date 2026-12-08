package tungnn.tutor.java.tool.aihistory.core.source;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;

public final class CopilotJetBrainsSource implements HistorySource {

    private final Path conversationsDir;
    private final Consumer<String> warnings;

    public CopilotJetBrainsSource(Path conversationsDir, Consumer<String> warnings) {
        this.conversationsDir = conversationsDir;
        this.warnings = warnings;
    }

    @Override
    public ToolKind kind() {
        return ToolKind.COPILOT;
    }

    @Override
    public List<HistoryEvent> read(TimeWindow window) {
        var events = new ArrayList<HistoryEvent>();
        var files = JsonlReaderUtils.findFiles(
                conversationsDir, file -> file.toString().endsWith(".jsonl"), window.from(), warnings);
        for (var file : files) {
            var sessionId = file.getParent().getFileName().toString();
            JsonlReaderUtils.readLines(
                    file,
                    node -> {
                        var timestamp = JsonlReaderUtils.instant(node, "timestamp");
                        var content = JsonlReaderUtils.text(node.path("data"), "content");
                        if ("user.message".equals(JsonlReaderUtils.text(node, "type"))
                                && timestamp != null
                                && window.contains(timestamp)
                                && content != null
                                && !content.isBlank()) {
                            events.add(new HistoryEvent(
                                    ToolKind.COPILOT,
                                    sessionId,
                                    timestamp,
                                    null,
                                    null,
                                    null,
                                    HistoryEvent.Kind.PROMPT,
                                    content,
                                    null));
                        }
                    },
                    warnings);
        }
        return events;
    }
}
