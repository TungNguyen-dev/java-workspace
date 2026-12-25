package tungnn.tutor.java.tool.hub.core.job;

import java.util.Map;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

public interface JobHistory {

    void start(String id, String owner, String toolId, Map<String, String> values, long startedAtMs);

    void finish(String id, JobStatus status, String error, ResultView result, ToolFile file);
}
