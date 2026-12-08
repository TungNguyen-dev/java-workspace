package tungnn.tutor.java.tool.aihistory.core.source;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;

public final class ClaudeCodeSource implements HistorySource {

    private static final Set<String> EDIT_TOOLS = Set.of("Edit", "Write", "MultiEdit", "NotebookEdit");
    private static final Set<String> SESSION_COMMANDS = Set.of(
            "/clear",
            "/compact",
            "/config",
            "/effort",
            "/exit",
            "/fast",
            "/login",
            "/logout",
            "/model",
            "/resume",
            "/status",
            "/usage");
    private static final List<String> INJECTED_PREFIXES = List.of(
            "<system-reminder",
            "<local-command-",
            "<task-notification",
            "<bash-",
            "<ide_",
            "<user-memory-input",
            "<cross-session-message",
            "[Request interrupted",
            "Caveat:");
    private static final Pattern COMMAND_NAME = Pattern.compile("<command-name>(.*?)</command-name>", Pattern.DOTALL);
    private static final Pattern COMMAND_ARGS = Pattern.compile("<command-args>(.*?)</command-args>", Pattern.DOTALL);
    private static final Pattern PASTED =
            Pattern.compile("<pasted_content[^>]*>.*?</pasted_content[^>]*>", Pattern.DOTALL);

    private final Path projectsDir;
    private final Consumer<String> warnings;

    public ClaudeCodeSource(Path projectsDir, Consumer<String> warnings) {
        this.projectsDir = projectsDir;
        this.warnings = warnings;
    }

    @Override
    public ToolKind kind() {
        return ToolKind.CLAUDE_CODE;
    }

    @Override
    public List<HistoryEvent> read(TimeWindow window) {
        var events = new ArrayList<HistoryEvent>();
        // resumed and forked sessions copy earlier records into the new file
        var seen = new HashSet<String>();
        var files = JsonlReaderUtils.findFiles(
                projectsDir, file -> file.toString().endsWith(".jsonl"), window.from(), warnings);
        for (var file : files) {
            JsonlReaderUtils.readLines(file, node -> collect(node, window, seen, events), warnings);
        }
        return events;
    }

    private void collect(JsonNode node, TimeWindow window, Set<String> seen, List<HistoryEvent> events) {
        var type = JsonlReaderUtils.text(node, "type");
        if (!"user".equals(type) && !"assistant".equals(type)) {
            return;
        }
        var timestamp = JsonlReaderUtils.instant(node, "timestamp");
        var entrypoint = JsonlReaderUtils.text(node, "entrypoint");
        // sdk runs are programs calling Claude, not work done by the user
        if (timestamp == null || !window.contains(timestamp) || entrypoint != null && entrypoint.startsWith("sdk")) {
            return;
        }
        var uuid = JsonlReaderUtils.text(node, "uuid");
        if (uuid != null && !seen.add(uuid)) {
            return;
        }
        var base = new HistoryEvent(
                ToolKind.CLAUDE_CODE,
                JsonlReaderUtils.text(node, "sessionId"),
                timestamp,
                JsonlReaderUtils.text(node, "cwd"),
                JsonlReaderUtils.text(node, "gitBranch"),
                null,
                HistoryEvent.Kind.ACTIVITY,
                null,
                null);
        var message = node.path("message");
        if ("assistant".equals(type)) {
            collectAssistant(base, message, events);
        } else if (isTypedByUser(node)) {
            var prompt = promptOf(message.path("content"));
            if (prompt != null) {
                events.add(event(base, null, HistoryEvent.Kind.PROMPT, prompt, null));
            }
        }
    }

    private void collectAssistant(HistoryEvent base, JsonNode message, List<HistoryEvent> events) {
        var model = JsonlReaderUtils.text(message, "model");
        if ("<synthetic>".equals(model)) {
            model = null;
        }
        events.add(event(base, model, HistoryEvent.Kind.ACTIVITY, null, null));
        for (var block : message.path("content")) {
            var name = JsonlReaderUtils.text(block, "name");
            if (name != null && EDIT_TOOLS.contains(name)) {
                var input = block.path("input");
                var path = JsonlReaderUtils.text(input, "file_path");
                if (path == null) {
                    path = JsonlReaderUtils.text(input, "notebook_path");
                }
                if (path != null) {
                    events.add(event(base, model, HistoryEvent.Kind.EDIT, null, path));
                }
            }
        }
    }

    private static boolean isTypedByUser(JsonNode node) {
        if (node.path("isSidechain").asBoolean(false)
                || node.path("isMeta").asBoolean(false)
                || node.path("isCompactSummary").asBoolean(false)
                || node.has("toolUseResult")) {
            return false;
        }
        var origin = JsonlReaderUtils.text(node.path("origin"), "kind");
        var source = JsonlReaderUtils.text(node, "promptSource");
        return (origin == null || origin.equals("human")) && !"system".equals(source) && !"sdk".equals(source);
    }

    private static String promptOf(JsonNode content) {
        var parts = new ArrayList<String>();
        if (content.isString()) {
            add(parts, content.stringValue());
        } else {
            for (var block : content) {
                if ("text".equals(JsonlReaderUtils.text(block, "type"))) {
                    add(parts, JsonlReaderUtils.text(block, "text"));
                }
            }
        }
        return parts.isEmpty() ? null : String.join(" ", parts);
    }

    private static void add(List<String> parts, String raw) {
        if (raw == null) {
            return;
        }
        var text = raw.strip();
        if (text.startsWith("<command-name>") || text.startsWith("<command-message>")) {
            text = commandOf(text);
        } else if (INJECTED_PREFIXES.stream().anyMatch(text::startsWith)) {
            return;
        } else {
            text = PASTED.matcher(text).replaceAll("[pasted]").strip();
        }
        if (text != null && !text.isEmpty()) {
            parts.add(text);
        }
    }

    private static String commandOf(String text) {
        var name = COMMAND_NAME.matcher(text);
        if (!name.find()) {
            return null;
        }
        var command = name.group(1).strip();
        if (SESSION_COMMANDS.contains(command)) {
            return null;
        }
        var args = COMMAND_ARGS.matcher(text);
        return args.find() ? (command + " " + args.group(1).strip()).strip() : command;
    }

    private static HistoryEvent event(
            HistoryEvent base, String model, HistoryEvent.Kind kind, String text, String filePath) {
        return new HistoryEvent(
                base.tool(),
                base.sessionId(),
                base.timestamp(),
                base.cwd(),
                base.branch(),
                model,
                kind,
                text,
                filePath);
    }
}
