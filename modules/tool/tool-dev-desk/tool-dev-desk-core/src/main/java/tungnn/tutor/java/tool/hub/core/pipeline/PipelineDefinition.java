package tungnn.tutor.java.tool.hub.core.pipeline;

import java.util.List;
import java.util.regex.Pattern;

public record PipelineDefinition(
        String id, String name, String description, String category, List<PipelineStep> steps) {

    private static final Pattern ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public PipelineDefinition {
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException(
                    "Pipeline id must use lower case letters, digits and dashes: " + id);
        }
        if (steps == null || steps.isEmpty()) {
            throw new IllegalArgumentException("Pipeline '" + id + "' has no steps");
        }
        steps = List.copyOf(steps);
        name = name == null || name.isBlank() ? id : name;
        description = description == null ? "" : description;
        category = category == null || category.isBlank() ? "pipeline" : category;
    }
}
