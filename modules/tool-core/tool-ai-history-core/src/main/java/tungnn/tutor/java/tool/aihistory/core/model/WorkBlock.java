package tungnn.tutor.java.tool.aihistory.core.model;

import java.time.Instant;
import java.util.List;

public record WorkBlock(
        ToolKind tool,
        String project,
        String projectPath,
        Instant start,
        Instant end,
        List<String> models,
        String branch,
        int promptCount,
        List<String> prompts,
        List<String> files,
        List<String> sessionIds,
        String summary) {

    public WorkBlock {
        models = List.copyOf(models);
        prompts = List.copyOf(prompts);
        files = List.copyOf(files);
        sessionIds = List.copyOf(sessionIds);
    }

    public WorkBlock withSummary(String value) {
        return new WorkBlock(
                tool, project, projectPath, start, end, models, branch, promptCount, prompts, files, sessionIds, value);
    }
}
