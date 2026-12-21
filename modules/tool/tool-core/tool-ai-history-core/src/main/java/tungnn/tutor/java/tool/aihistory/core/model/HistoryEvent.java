package tungnn.tutor.java.tool.aihistory.core.model;

import java.time.Instant;

public record HistoryEvent(
        ToolKind tool,
        String sessionId,
        Instant timestamp,
        String cwd,
        String branch,
        String model,
        Kind kind,
        String text,
        String filePath) {

    public enum Kind {
        PROMPT,
        EDIT,
        ACTIVITY
    }
}
