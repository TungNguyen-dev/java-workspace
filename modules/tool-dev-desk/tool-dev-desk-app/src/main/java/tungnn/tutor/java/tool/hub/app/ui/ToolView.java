package tungnn.tutor.java.tool.hub.app.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolLayout;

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
        for (FieldView f : subset) {
            int idx = f.group() == null ? -1 : names.indexOf(f.group());
            boolean extendsPlain = f.group() == null && !names.isEmpty() && names.get(names.size() - 1) == null;
            if (idx >= 0) {
                members.get(idx).add(f);
            } else if (extendsPlain) {
                members.get(members.size() - 1).add(f);
            } else {
                names.add(f.group());
                members.add(new ArrayList<>(List.of(f)));
            }
        }
        List<FieldGroup> groups = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            groups.add(new FieldGroup(name, ParamSpec.ADVANCED.equals(name), members.get(i)));
        }
        // the collapsed Advanced group goes last, so it sits right above the Run button
        groups.sort(Comparator.comparing(FieldGroup::collapsible));
        return groups;
    }
}
