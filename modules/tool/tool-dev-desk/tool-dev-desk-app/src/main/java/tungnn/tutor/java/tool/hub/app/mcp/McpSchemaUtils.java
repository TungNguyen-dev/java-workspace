package tungnn.tutor.java.tool.hub.app.mcp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.Widget;

public final class McpSchemaUtils {
    private static final Pattern INVALID_NAME_CHARS = Pattern.compile("[^a-zA-Z0-9_-]");
    private static final int MAX_NAME_LENGTH = 64;

    private McpSchemaUtils() {}

    public static String toolName(String id) {
        String name = INVALID_NAME_CHARS.matcher(id).replaceAll("_");
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }

    public static String description(ToolDescriptor descriptor) {
        String text = descriptor.description() == null ? descriptor.name() : descriptor.description();
        return descriptor.category() == null || descriptor.category().isBlank()
                ? text
                : text + " (category: " + descriptor.category() + ")";
    }

    public static Map<String, Object> inputSchema(List<FieldView> fields) {
        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();
        for (FieldView field : fields) {
            properties.put(field.name(), property(field));
            // a conditional field is only required once its condition holds, and a field with a default is filled
            // in by the binder, as the web form pre-fills it; the schema can express neither
            if (field.required() && field.visibleWhen() == null && field.defaultValue() == null) {
                required.add(field.name());
            }
        }
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        if (!required.isEmpty()) schema.put("required", required);
        return schema;
    }

    private static Map<String, Object> property(FieldView field) {
        Map<String, Object> property = new LinkedHashMap<>();
        switch (field.widget()) {
            case CHECKBOX -> property.put("type", "boolean");
            case NUMBER -> property.put("type", "number");
            case SELECT -> {
                property.put("type", "string");
                property.put("enum", field.options());
            }
            case FILE -> {
                if (field.multiple() && !field.directory()) {
                    property.put("type", "array");
                    property.put("items", Map.of("type", "string"));
                } else {
                    property.put("type", "string");
                }
            }
            default -> property.put("type", "string");
        }
        property.put("description", describe(field));
        return property;
    }

    private static String describe(FieldView field) {
        StringBuilder text = new StringBuilder(field.description() == null ? field.name() : field.description());
        if (field.widget() == Widget.FILE) {
            text.append(
                    field.directory()
                            ? ". Absolute path of a local directory; every file inside it is sent"
                            : field.multiple() ? ". Absolute paths of local files" : ". Absolute path of a local file");
        }
        var hint = field.mcpHint() != null && !field.mcpHint().isBlank() ? field.mcpHint() : field.hint();
        if (hint != null && !hint.isBlank()) text.append(". ").append(hint);
        if (field.defaultValue() != null) text.append(". Default: ").append(field.defaultValue());
        if (field.locked()) text.append(". Always on, cannot be changed");
        if (field.visibleWhen() != null) {
            text.append(". Only used when ")
                    .append(ParamSpec.controllerOf(field.visibleWhen()))
                    .append('=')
                    .append(field.visibleWhen().substring(field.visibleWhen().indexOf('=') + 1));
        }
        if (field.optionsBy() != null) {
            text.append(". Options depend on ").append(field.optionsBy()).append(": ");
            var parts = new ArrayList<String>();
            field.optionsByValue().forEach((key, values) -> parts.add(key + " -> " + String.join(", ", values)));
            text.append(String.join("; ", parts));
        }
        return text.toString();
    }
}
