package tungnn.tutor.java.tool.aihistory.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public record AiHistoryConfig(
        Path home, Path claudeDir, Path codexDir, Path vsCodeDir, Path copilotDir, List<Path> excludes) {

    public AiHistoryConfig {
        excludes = List.copyOf(excludes);
    }

    public static AiHistoryConfig fromEnv(Map<String, String> env, List<String> extraExcludes) {
        var home = Path.of(env.getOrDefault("HOME", System.getProperty("user.home")));
        var excludes = new ArrayList<Path>();
        var configured = new ArrayList<String>(extraExcludes);
        configured.add(env.getOrDefault("AI_HISTORY_EXCLUDES", ""));
        configured.stream()
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::strip)
                .filter(value -> !value.isEmpty())
                .forEach(value -> excludes.add(expand(value, home)));
        return new AiHistoryConfig(
                home,
                dir(env, "AI_HISTORY_CLAUDE_DIR", home, ".claude/projects"),
                dir(env, "AI_HISTORY_CODEX_DIR", home, ".codex/sessions"),
                dir(env, "AI_HISTORY_VSCODE_DIR", home, defaultVsCodeDir()),
                dir(env, "AI_HISTORY_COPILOT_DIR", home, ".copilot/jb"),
                excludes);
    }

    private static String defaultVsCodeDir() {
        var os = System.getProperty("os.name").toLowerCase();
        if (os.startsWith("mac")) {
            return "Library/Application Support/Code/User/workspaceStorage";
        }
        return os.startsWith("windows")
                ? "AppData/Roaming/Code/User/workspaceStorage"
                : ".config/Code/User/workspaceStorage";
    }

    private static Path dir(Map<String, String> env, String key, Path home, String fallback) {
        var value = env.get(key);
        return value == null || value.isBlank() ? home.resolve(fallback) : expand(value.strip(), home);
    }

    private static Path expand(String value, Path home) {
        var path = value.startsWith("~/") ? home.resolve(value.substring(2)) : Path.of(value);
        return path.toAbsolutePath().normalize();
    }
}
