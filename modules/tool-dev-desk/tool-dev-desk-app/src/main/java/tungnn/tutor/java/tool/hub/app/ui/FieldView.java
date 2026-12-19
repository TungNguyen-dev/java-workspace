package tungnn.tutor.java.tool.hub.app.ui;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;

public record FieldView(
        String name,
        String label,
        Widget widget,
        List<String> options,
        boolean required,
        String description,
        String defaultValue,
        String hint,
        String group,
        boolean multiple,
        boolean directory,
        String visibleWhen,
        String mcpHint,
        boolean locked,
        String optionsBy,
        Map<String, List<String>> optionsByValue) {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public Optional<List<String>> allowedOptions(Object controllerValue) {
        if (optionsBy == null || controllerValue == null || String.valueOf(controllerValue).isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(optionsByValue.get(String.valueOf(controllerValue)));
    }

    public String optionsMapJson() {
        if (optionsBy == null) return null;
        return JSON.writeValueAsString(optionsByValue);
    }
}
