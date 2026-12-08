package tungnn.tutor.java.tool.aihistory.core.source;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;

public final class CodexSource implements HistorySource {

    private static final List<String> INJECTED_PREFIXES = List.of(
            "<environment_context",
            "<app-context",
            "<codex_",
            "<user_instructions",
            "<recommended_plugins",
            "<turn_aborted",
            "<skill",
            "<subagent_notification",
            "# AGENTS.md");
    private static final Pattern PATCHED_FILE =
            Pattern.compile("\\*\\*\\* (?:Update|Add|Delete) File: (.+?)(?=\\\\n|\\n|[\"'`]|$)");

    private final Path sessionsDir;
    private final Consumer<String> warnings;

    public CodexSource(Path sessionsDir, Consumer<String> warnings) {
        this.sessionsDir = sessionsDir;
        this.warnings = warnings;
    }

    @Override
    public ToolKind kind() {
        return ToolKind.CODEX;
    }

    private static final class Session {
        private String id;
        private String cwd;
        private String branch;
        private String model;
        private boolean subagent;
        private Instant importedUntil = Instant.MIN;
    }

    @Override
    public List<HistoryEvent> read(TimeWindow window) {
        var events = new ArrayList<HistoryEvent>();
        var files = JsonlReaderUtils.findFiles(
                sessionsDir, file -> file.toString().endsWith(".jsonl"), window.from(), warnings);
        var imports = importedThreads();
        for (var file : files) {
            var session = new Session();
            JsonlReaderUtils.readLines(file, node -> collect(node, window, session, imports, events), warnings);
        }
        return events;
    }

    private Map<String, Instant> importedThreads() {
        // Codex can copy the sessions of other agents into its own history; that copy is not new work
        var imports = new HashMap<String, Instant>();
        var file = sessionsDir.resolveSibling("external_agent_session_imports.json");
        var document = Files.isRegularFile(file) ? JsonlReaderUtils.readDocument(file, warnings) : null;
        if (document == null) {
            return imports;
        }
        for (var record : document.path("records")) {
            var thread = JsonlReaderUtils.text(record, "imported_thread_id");
            var importedAt = record.path("imported_at").asLong(0);
            if (thread != null && importedAt > 0) {
                imports.put(thread, Instant.ofEpochSecond(importedAt).plusSeconds(5));
            }
        }
        return imports;
    }

    private void collect(
            JsonNode node,
            TimeWindow window,
            Session session,
            Map<String, Instant> imports,
            List<HistoryEvent> events) {
        var type = JsonlReaderUtils.text(node, "type");
        var payload = node.path("payload");
        if ("session_meta".equals(type)) {
            session.id = JsonlReaderUtils.text(payload, "id");
            session.importedUntil = imports.getOrDefault(session.id, Instant.MIN);
            session.cwd = JsonlReaderUtils.text(payload, "cwd");
            session.branch = JsonlReaderUtils.text(payload.path("git"), "branch");
            session.subagent = payload.path("source").has("subagent")
                    || "subagent".equals(JsonlReaderUtils.text(payload, "thread_source"));
            return;
        }
        if ("turn_context".equals(type)) {
            var cwd = JsonlReaderUtils.text(payload, "cwd");
            if (cwd != null) {
                session.cwd = cwd;
            }
            session.model = JsonlReaderUtils.text(payload, "model");
            return;
        }
        var timestamp = JsonlReaderUtils.instant(node, "timestamp");
        if (!"response_item".equals(type) || timestamp == null || !window.contains(timestamp)) {
            return;
        }
        if (timestamp.isBefore(session.importedUntil)) {
            return;
        }
        events.add(event(session, node, HistoryEvent.Kind.ACTIVITY, null, null));
        var itemType = JsonlReaderUtils.text(payload, "type");
        if ("message".equals(itemType) && "user".equals(JsonlReaderUtils.text(payload, "role"))) {
            var prompt = promptOf(payload.path("content"));
            // the prompts of a sub agent are written by its parent agent, not by the user
            if (prompt != null && !session.subagent) {
                events.add(event(session, node, HistoryEvent.Kind.PROMPT, prompt, null));
            }
        } else if ("custom_tool_call".equals(itemType) || "function_call".equals(itemType)) {
            collectEdits(node, payload, session, events);
        }
    }

    private void collectEdits(JsonNode node, JsonNode payload, Session session, List<HistoryEvent> events) {
        var input = JsonlReaderUtils.text(payload, "input");
        if (input == null) {
            input = JsonlReaderUtils.text(payload, "arguments");
        }
        if (input == null || !input.contains("*** Begin Patch")) {
            return;
        }
        // patches arrive both raw and inside a script string, where line breaks are the two characters \n
        var matcher = PATCHED_FILE.matcher(input);
        while (matcher.find()) {
            var path = matcher.group(1).strip();
            if (!path.startsWith("/") && session.cwd != null) {
                path = session.cwd + "/" + path;
            }
            events.add(event(session, node, HistoryEvent.Kind.EDIT, null, path));
        }
    }

    private static String promptOf(JsonNode content) {
        var parts = new ArrayList<String>();
        for (var block : content) {
            var text = JsonlReaderUtils.text(block, "text");
            if (text == null) {
                continue;
            }
            var stripped = text.strip();
            if (!stripped.isEmpty() && INJECTED_PREFIXES.stream().noneMatch(stripped::startsWith)) {
                parts.add(stripped);
            }
        }
        return parts.isEmpty() ? null : String.join(" ", parts);
    }

    private static HistoryEvent event(
            Session session, JsonNode node, HistoryEvent.Kind kind, String text, String filePath) {
        return new HistoryEvent(
                ToolKind.CODEX,
                session.id,
                JsonlReaderUtils.instant(node, "timestamp"),
                session.cwd,
                session.branch,
                session.model,
                kind,
                text,
                filePath);
    }
}
