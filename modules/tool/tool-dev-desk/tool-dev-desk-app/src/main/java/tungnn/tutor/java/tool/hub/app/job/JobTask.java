package tungnn.tutor.java.tool.hub.app.job;

import tungnn.tutor.java.tool.hub.api.ToolResult;

@FunctionalInterface
public interface JobTask {

    ToolResult run(Job job) throws Exception;
}
