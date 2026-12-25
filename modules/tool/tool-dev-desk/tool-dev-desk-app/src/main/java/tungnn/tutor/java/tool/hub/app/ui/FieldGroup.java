package tungnn.tutor.java.tool.hub.app.ui;

import java.util.List;
import java.util.Map;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.Widget;

public record FieldGroup(String name, boolean collapsible, List<FieldView> fields, List<FieldGroup> subgroups) {
    public boolean allCheckboxes() {
        return !fields.isEmpty() && fields.stream().allMatch(f -> f.widget() == Widget.CHECKBOX);
    }

    public boolean hasError(Map<String, String> errors) {
        return errors != null
                && (fields.stream().anyMatch(f -> errors.containsKey(f.name()))
                        || subgroups.stream().anyMatch(group -> group.hasError(errors)));
    }
}
