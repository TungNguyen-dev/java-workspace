package tungnn.tutor.java.tool.aihistory.core.model;

public enum ToolKind {
    CLAUDE_CODE("claude"),
    CODEX("codex"),
    COPILOT("copilot");

    private final String cliName;

    ToolKind(String cliName) {
        this.cliName = cliName;
    }

    public String cliName() {
        return cliName;
    }
}
