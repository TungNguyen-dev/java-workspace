package tungnn.tutor.java.claude.cli;

public enum ClaudeCliMode {
    CHAT("claude-chat"),
    SESSION("claude-session"),
    SKILL("claude-skill");

    private final String engineName;

    ClaudeCliMode(String engineName) {
        this.engineName = engineName;
    }

    public String engineName() {
        return engineName;
    }
}
