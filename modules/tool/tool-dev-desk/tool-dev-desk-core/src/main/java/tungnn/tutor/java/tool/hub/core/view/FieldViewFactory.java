package tungnn.tutor.java.tool.hub.core.view;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import tungnn.tutor.java.tool.hub.api.ParamSpec;

public final class FieldViewFactory {
    private FieldViewFactory() {}

    public static FieldView of(ParamSpec p) {
        String type = p.type() == null ? "string" : p.type().trim();
        String lower = type.toLowerCase(Locale.ROOT);
        List<String> options = List.of();
        Widget widget;
        if (lower.startsWith("enum:")) {
            widget = Widget.SELECT;
            options = Arrays.stream(type.substring("enum:".length()).split("\\|"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        } else {
            widget = switch (lower) {
                case "text" -> Widget.TEXTAREA;
                case "number" -> Widget.NUMBER;
                case "boolean" -> Widget.CHECKBOX;
                case "file", "files", "folder" -> Widget.FILE;
                default -> Widget.INPUT;
            };
        }
        String label = p.description() != null && !p.description().isBlank() ? p.description() : p.name();
        String group =
                p.group() == null || p.group().isBlank() ? null : p.group().trim();
        return new FieldView(
                p.name(),
                label,
                widget,
                options,
                p.required(),
                p.description(),
                p.defaultValue(),
                p.hint(),
                group,
                lower.equals("files") || lower.equals("folder"),
                lower.equals("folder"),
                p.visibleWhen(),
                p.mcpHint(),
                p.locked(),
                p.optionsBy(),
                p.optionsByValue());
    }

    public static List<FieldView> of(List<ParamSpec> params) {
        return params == null
                ? List.of()
                : params.stream().map(FieldViewFactory::of).toList();
    }
}
