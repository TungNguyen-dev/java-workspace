package tungnn.tutor.java.tool.hub.api;

public record ParamSpec(
        String name,
        String type,
        boolean required,
        String description,
        String defaultValue,
        String hint,
        String group) {
    public static final String ADVANCED = "Advanced";

    public ParamSpec(String name, String type, boolean required, String description, String defaultValue, String hint) {
        this(name, type, required, description, defaultValue, hint, null);
    }

    public ParamSpec(String name, String type, boolean required, String description, String defaultValue) {
        this(name, type, required, description, defaultValue, null, null);
    }

    public ParamSpec(String name, String type, boolean required, String description) {
        this(name, type, required, description, null, null, null);
    }
}
