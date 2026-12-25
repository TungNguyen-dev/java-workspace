package tungnn.tutor.java.tool.hub.app.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.Widget;

public record ToolView(ToolDescriptor descriptor, ToolLayout layout, List<FieldView> fields) {
    public String id() {
        return descriptor.id();
    }

    public String name() {
        return descriptor.name() == null || descriptor.name().isBlank() ? descriptor.id() : descriptor.name();
    }

    public String description() {
        return descriptor.description();
    }

    public String category() {
        return descriptor.category() == null || descriptor.category().isBlank() ? "other" : descriptor.category();
    }

    public String template() {
        return "tools/" + layout.name().toLowerCase(Locale.ROOT);
    }

    public FieldView primaryText() {
        return fields.stream()
                .filter(f -> f.widget() == Widget.TEXTAREA)
                .findFirst()
                .or(() -> fields.stream().filter(f -> f.widget().isText()).findFirst())
                .orElse(null);
    }

    public List<FieldView> secondaryFields() {
        FieldView primary = primaryText();
        return fields.stream().filter(f -> f != primary).toList();
    }

    public List<FieldView> fileFields() {
        return fields.stream().filter(f -> f.widget() == Widget.FILE).toList();
    }

    public List<FieldView> nonFileFields() {
        return fields.stream().filter(f -> f.widget() != Widget.FILE).toList();
    }

    public List<FieldGroup> groupsOf(List<FieldView> subset) {
        List<String> names = new ArrayList<>();
        List<List<FieldView>> members = new ArrayList<>();
        List<Map<String, List<FieldView>>> children = new ArrayList<>();
        for (FieldView f : subset) {
            String name = f.group();
            String child = null;
            var prefix = ParamSpec.ADVANCED + ParamSpec.GROUP_SEPARATOR;
            // only Advanced nests, so a "/" in any other group name stays part of the name
            if (name != null && name.startsWith(prefix)) {
                child = name.substring(prefix.length());
                name = ParamSpec.ADVANCED;
            }
            int idx = name == null ? -1 : names.indexOf(name);
            boolean extendsPlain = name == null && !names.isEmpty() && names.get(names.size() - 1) == null;
            if (extendsPlain) {
                idx = names.size() - 1;
            }
            if (idx < 0) {
                idx = names.size();
                names.add(name);
                members.add(new ArrayList<>());
                children.add(new LinkedHashMap<>());
            }
            if (child == null) {
                boolean titled = name != null && !ParamSpec.ADVANCED.equals(name);
                members.get(idx).add(titled ? inSubgroup(name, f) : f);
            } else {
                children.get(idx)
                        .computeIfAbsent(child, key -> new ArrayList<>())
                        .add(inSubgroup(child, f));
            }
        }
        List<FieldGroup> groups = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            var subgroups = children.get(i).entrySet().stream()
                    .map(entry -> new FieldGroup(entry.getKey(), true, entry.getValue(), List.of()))
                    .toList();
            groups.add(new FieldGroup(name, ParamSpec.ADVANCED.equals(name), members.get(i), subgroups));
        }
        // the collapsed Advanced group goes last, so it sits right above the Run button
        groups.sort(Comparator.comparing(FieldGroup::collapsible));
        return groups;
    }

    // the group title already says what the field belongs to, so the label drops it
    private static FieldView inSubgroup(String subgroup, FieldView field) {
        var prefix = subgroup + " ";
        if (!field.label().startsWith(prefix) || field.label().length() == prefix.length()) {
            return field;
        }
        var rest = field.label().substring(prefix.length());
        return field.withLabel(Character.toUpperCase(rest.charAt(0)) + rest.substring(1));
    }
}
