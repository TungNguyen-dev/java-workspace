package tungnn.tutor.java.tool.hub.core.pipeline;

import java.util.LinkedHashMap;
import java.util.Map;

public record PipelineStep(String toolId, String label, Map<String, String> params, String inputParam) {

    private static final String DEFAULT_INPUT_PARAM = "file";

    public PipelineStep {
        if (toolId == null || toolId.isBlank()) {
            throw new IllegalArgumentException("Every pipeline step needs a toolId");
        }
        if (toolId.startsWith(PipelineTool.ID_PREFIX)) {
            throw new IllegalArgumentException("A pipeline cannot run another pipeline: " + toolId);
        }
        label = label == null || label.isBlank() ? toolId : label;
        params = params == null ? Map.of() : new LinkedHashMap<>(params);
        inputParam = inputParam == null || inputParam.isBlank() ? DEFAULT_INPUT_PARAM : inputParam;
    }
}
