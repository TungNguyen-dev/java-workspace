package tungnn.tutor.java.tool.hub.api;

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
        boolean locked) {
    public static final String ADVANCED = "Advanced";

    public ParamSpec {
        if (visibleWhen != null && visibleWhen.indexOf('=') < 1) {
            throw new IllegalArgumentException("visibleWhen must look like name=value: " + visibleWhen);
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

    public ParamSpec withVisibleWhen(String condition) {
        return new ParamSpec(name, type, required, description, defaultValue, hint, group, condition, mcpHint, locked);
    }

    public ParamSpec withMcpHint(String text) {
        return new ParamSpec(name, type, required, description, defaultValue, hint, group, visibleWhen, text, locked);
    }

    public ParamSpec withLocked() {
        return new ParamSpec(name, type, required, description, defaultValue, hint, group, visibleWhen, mcpHint, true);
    }

    public static String controllerOf(String condition) {
        return condition.substring(0, condition.indexOf('='));
    }

    public static boolean matches(String condition, Object value) {
        return condition.substring(condition.indexOf('=') + 1).equals(String.valueOf(value));
    }
}
