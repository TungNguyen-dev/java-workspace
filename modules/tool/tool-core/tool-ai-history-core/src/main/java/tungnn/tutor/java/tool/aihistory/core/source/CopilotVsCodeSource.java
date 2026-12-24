package tungnn.tutor.java.tool.aihistory.core.source;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;

public final class CopilotVsCodeSource implements HistorySource {

    private final Path workspaceStorageDir;
    private final Consumer<String> warnings;

    public CopilotVsCodeSource(Path workspaceStorageDir, Consumer<String> warnings) {
        this.workspaceStorageDir = workspaceStorageDir;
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
                workspaceStorageDir,
                file -> file.toString().endsWith(".json")
                        && file.getParent().getFileName().toString().equals("chatSessions"),
                window.from(),
                warnings);
        for (var file : files) {
            collect(file, window, events);
        }
        return events;
    }

    private void collect(Path file, TimeWindow window, List<HistoryEvent> events) {
        var session = JsonlReaderUtils.readDocument(file, warnings);
        if (session == null) {
            return;
        }
        var cwd = workspaceFolder(file.getParent().getParent().resolve("workspace.json"));
        var sessionId = JsonlReaderUtils.text(session, "sessionId");
        for (var request : session.path("requests")) {
            var timestamp = JsonlReaderUtils.instant(request, "timestamp");
            var text = JsonlReaderUtils.text(request.path("message"), "text");
            if (timestamp == null || !window.contains(timestamp) || text == null || text.isBlank()) {
                continue;
            }
            events.add(new HistoryEvent(
                    ToolKind.COPILOT,
                    sessionId,
                    timestamp,
                    cwd,
                    null,
                    JsonlReaderUtils.text(request, "modelId"),
                    HistoryEvent.Kind.PROMPT,
                    text,
                    null));
        }
    }

    private String workspaceFolder(Path workspaceFile) {
        if (!Files.isRegularFile(workspaceFile)) {
            return null;
        }
        var workspace = JsonlReaderUtils.readDocument(workspaceFile, warnings);
        var folder = workspace == null ? null : JsonlReaderUtils.text(workspace, "folder");
        if (folder == null || !folder.startsWith("file:")) {
            return null;
        }
        try {
            return Path.of(URI.create(folder)).toString();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
