package tungnn.tutor.java.tool.hub.api;

public record ToolResult(boolean success, Object data, String message, boolean incomplete) {
    public ToolResult(boolean success, Object data, String message) {
        this(success, data, message, false);
    }

    public static ToolResult ok(Object data) {
        return new ToolResult(true, data, null);
    }

    public static ToolResult incomplete(Object data, String message) {
        return new ToolResult(true, data, message, true);
    }

    public static ToolResult fail(String msg) {
        return new ToolResult(false, null, msg);
    }
}
