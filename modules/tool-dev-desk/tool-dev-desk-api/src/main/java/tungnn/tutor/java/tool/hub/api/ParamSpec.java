package tungnn.tutor.java.tool.hub.api;

public record ParamSpec(
        String name, String type, boolean required, String description, String defaultValue, String hint) {
    public ParamSpec(String name, String type, boolean required, String description, String defaultValue) {
        this(name, type, required, description, defaultValue, null);
    }

    public ParamSpec(String name, String type, boolean required, String description) {
        this(name, type, required, description, null, null);
    }
}
