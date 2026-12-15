package tungnn.tutor.java.tool.hub.app.ui;

import java.util.List;
import java.util.Map;

public record FieldGroup(String name, boolean collapsible, List<FieldView> fields) {
    public boolean allCheckboxes() {
        return !fields.isEmpty() && fields.stream().allMatch(f -> f.widget() == Widget.CHECKBOX);
    }

    public boolean touched(Map<String, String> values, Map<String, String> errors) {
        return fields.stream().anyMatch(f -> {
            String v = values == null ? null : values.get(f.name());
            return (errors != null && errors.containsKey(f.name()))
                    || (v != null && !v.isBlank() && !v.equals(f.defaultValue()));
        });
    }
}
