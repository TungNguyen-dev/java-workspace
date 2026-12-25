package tungnn.tutor.java.tool.hub.app.run;

import java.util.Map;
import tungnn.tutor.java.tool.hub.core.job.JobStatus;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

public record Run(
        String id, String toolId, JobStatus status, Map<String, String> values, String error, ResultView result) {}
