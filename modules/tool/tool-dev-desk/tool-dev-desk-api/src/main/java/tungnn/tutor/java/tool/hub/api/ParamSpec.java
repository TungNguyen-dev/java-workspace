package tungnn.tutor.java.tool.hub.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record ParamSpec(
        String name,
        String type,
        boolean required,
        String description,
        String defaultValue,
        String hint,
        String group,
        String visibleWhen,
        String mcpHint,
        boolean locked,
        String optionsBy,
        Map<String, List<String>> optionsByValue) {
    public static final String ADVANCED = "Advanced";
    public static final String GROUP_SEPARATOR = "/";

    public ParamSpec {
        if (visibleWhen != null && visibleWhen.indexOf('=') < 1) {
            throw new IllegalArgumentException("visibleWhen must look like name=value: " + visibleWhen);
        }
        if (optionsBy != null) {
            if (optionsBy.isBlank() || optionsByValue == null) {
                throw new IllegalArgumentException("optionsBy needs a controller name and its options");
            }
            var copy = new LinkedHashMap<String, List<String>>();
            optionsByValue.forEach((key, value) -> copy.put(key, List.copyOf(value)));
            optionsByValue = java.util.Collections.unmodifiableMap(copy);
        } else {
            optionsByValue = null;
        }
    }

    public ParamSpec(
            String name,
            String type,
            boolean required,
            String description,
            String defaultValue,
            String hint,
            String group,
            String visibleWhen,
            String mcpHint,
            boolean locked) {
        this(name, type, required, description, defaultValue, hint, group, visibleWhen, mcpHint, locked, null, null);
    }

    public ParamSpec(
            String name,
            String type,
            boolean required,
            String description,
            String defaultValue,
            String hint,
            String group,
            String visibleWhen,
            String mcpHint) {
        this(name, type, required, description, defaultValue, hint, group, visibleWhen, mcpHint, false);
    }

    public ParamSpec(
            String name,
            String type,
            boolean required,
            String description,
            String defaultValue,
            String hint,
            String group,
            String visibleWhen) {
        this(name, type, required, description, defaultValue, hint, group, visibleWhen, null, false);
    }

    public ParamSpec(
            String name,
            String type,
            boolean required,
            String description,
            String defaultValue,
            String hint,
            String group) {
        this(name, type, required, description, defaultValue, hint, group, null, null, false);
    }

    public ParamSpec(String name, String type, boolean required, String description, String defaultValue, String hint) {
        this(name, type, required, description, defaultValue, hint, null, null, null, false);
    }

    public ParamSpec(String name, String type, boolean required, String description, String defaultValue) {
        this(name, type, required, description, defaultValue, null, null, null, null, false);
    }

    public ParamSpec(String name, String type, boolean required, String description) {
        this(name, type, required, description, null, null, null, null, null, false);
    }

    public static String advancedSubgroup(String name) {
        return ADVANCED + GROUP_SEPARATOR + name;
    }

    public ParamSpec withVisibleWhen(String condition) {
        return new ParamSpec(
                name,
                type,
                required,
                description,
                defaultValue,
                hint,
                group,
                condition,
                mcpHint,
                locked,
                optionsBy,
                optionsByValue);
    }

    public ParamSpec withMcpHint(String text) {
        return new ParamSpec(
                name,
                type,
                required,
                description,
                defaultValue,
                hint,
                group,
                visibleWhen,
                text,
                locked,
                optionsBy,
                optionsByValue);
    }

    public ParamSpec withLocked() {
        return new ParamSpec(
                name,
                type,
                required,
                description,
                defaultValue,
                hint,
                group,
                visibleWhen,
                mcpHint,
                true,
                optionsBy,
                optionsByValue);
    }

    public ParamSpec withOptionsBy(String controller, Map<String, List<String>> options) {
        return new ParamSpec(
                name,
                type,
                required,
                description,
                defaultValue,
                hint,
                group,
                visibleWhen,
                mcpHint,
                locked,
                controller,
                options);
    }

    public Optional<List<String>> allowedOptions(Object controllerValue) {
        if (optionsBy == null
                || controllerValue == null
                || String.valueOf(controllerValue).isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(optionsByValue.get(String.valueOf(controllerValue)));
    }

    public static String controllerOf(String condition) {
        return condition.substring(0, condition.indexOf('='));
    }

    public static boolean matches(String condition, Object value) {
        return condition.substring(condition.indexOf('=') + 1).equals(String.valueOf(value));
    }
}
