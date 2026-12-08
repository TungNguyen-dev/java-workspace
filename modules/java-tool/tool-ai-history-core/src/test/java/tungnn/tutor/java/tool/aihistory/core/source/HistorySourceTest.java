package tungnn.tutor.java.tool.aihistory.core.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.aihistory.core.aggregate.TimeWindow;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;

class HistorySourceTest {

    private static final TimeWindow WINDOW =
            new TimeWindow(Instant.parse("2026-06-10T00:00:00Z"), Instant.parse("2026-06-11T00:00:00Z"));

    @TempDir
    Path root;

    private final List<String> warnings = new ArrayList<>();

    private Path write(String path, String... lines) throws IOException {
        var file = root.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.write(file, List.of(lines));
    }

    private static List<String> prompts(List<HistoryEvent> events) {
        return events.stream()
                .filter(event -> event.kind() == HistoryEvent.Kind.PROMPT)
                .map(HistoryEvent::text)
                .toList();
    }

    private static List<String> files(List<HistoryEvent> events) {
        return events.stream()
                .filter(event -> event.kind() == HistoryEvent.Kind.EDIT)
                .map(HistoryEvent::filePath)
                .toList();
    }

    private static String claudeUser(String uuid, String extra, String content) {
        return """
            {"type":"user","uuid":"%s","timestamp":"2026-06-10T01:00:00Z",%s"message":{"content":%s}}\
            """.formatted(uuid, extra, content);
    }

    @Test
    void claudeShouldKeepOnlyWhatTheUserTyped() throws IOException {
        write(
                "projects/demo/s1.jsonl",
                claudeUser("1", "", "\"typed\""),
                claudeUser("2", "\"toolUseResult\":{},", "[{\"type\":\"tool_result\",\"content\":\"secret\"}]"),
                claudeUser("3", "\"isMeta\":true,", "\"meta\""),
                claudeUser("4", "\"isSidechain\":true,", "\"from parent agent\""),
                claudeUser("5", "", "\"<system-reminder>x</system-reminder>\""),
                claudeUser("6", "", "\"<command-name>/clear</command-name>\""),
                claudeUser(
                        "7",
                        "",
                        "\"<command-message>plan</command-message><command-name>/plan</command-name>"
                                + "<command-args>add tool</command-args>\""),
                claudeUser("8", "\"entrypoint\":\"sdk-cli\",", "\"program\""),
                claudeUser("1", "", "\"typed\""),
                "{\"type\":\"user\",\"timest");

        var events = new ClaudeCodeSource(root.resolve("projects"), warnings::add).read(WINDOW);

        assertThat(prompts(events)).containsExactly("typed", "/plan add tool");
        assertThat(warnings).isEmpty();
    }

    @Test
    void claudeShouldReadEditsOfSubagents() throws IOException {
        write("projects/demo/s1/subagents/a.jsonl", """
            {"type":"assistant","isSidechain":true,"timestamp":"2026-06-10T01:00:00Z","message":{"model":"m1",\
            "content":[{"type":"tool_use","name":"Write","input":{"file_path":"/work/A.java"}}]}}\
            """);

        var events = new ClaudeCodeSource(root.resolve("projects"), warnings::add).read(WINDOW);

        assertThat(files(events)).containsExactly("/work/A.java");
    }

    private static String codexMeta(String id) {
        return """
            {"timestamp":"2026-06-09T23:00:00Z","type":"session_meta","payload":{"id":"%s","cwd":"/work/demo"}}\
            """.formatted(id);
    }

    private static String codexMessage(String time, String role, String text) {
        return """
            {"timestamp":"%s","type":"response_item","payload":{"type":"message","role":"%s",\
            "content":[{"type":"input_text","text":"%s"}]}}\
            """.formatted(time, role, text);
    }

    @Test
    void codexShouldReadASessionStartedBeforeTheWindow() throws IOException {
        write(
                "sessions/2026/06/09/rollout-a.jsonl",
                codexMeta("t1"),
                codexMessage("2026-06-09T23:00:00Z", "user", "yesterday"),
                codexMessage("2026-06-10T01:00:00Z", "developer", "rules"),
                codexMessage("2026-06-10T01:00:00Z", "user", "<environment_context>x</environment_context>"),
                codexMessage("2026-06-10T01:00:00Z", "user", "today"),
                """
                {"timestamp":"2026-06-10T01:01:00Z","type":"response_item","payload":{"type":"custom_tool_call",\
                "input":"*** Begin Patch\\n*** Update File: src/A.java\\n*** End Patch"}}\
                """);

        var events = new CodexSource(root.resolve("sessions"), warnings::add).read(WINDOW);

        assertThat(prompts(events)).containsExactly("today");
        assertThat(files(events)).containsExactly("/work/demo/src/A.java");
    }

    @Test
    void codexShouldSkipTheImportedPartOfAThread() throws IOException {
        var importedAt = Instant.parse("2026-06-10T01:00:00Z").getEpochSecond();
        write(
                "external_agent_session_imports.json",
                "{\"records\":[{\"imported_thread_id\":\"t1\",\"imported_at\":%d}]}".formatted(importedAt));
        write(
                "sessions/rollout-a.jsonl",
                codexMeta("t1"),
                codexMessage("2026-06-10T01:00:00Z", "user", "copied from another tool"),
                codexMessage("2026-06-10T02:00:00Z", "user", "continued here"));

        var events = new CodexSource(root.resolve("sessions"), warnings::add).read(WINDOW);

        assertThat(prompts(events)).containsExactly("continued here");
    }

    @Test
    void copilotVsCodeShouldReadPromptsWithTheWorkspaceFolder() throws IOException {
        write("storage/w1/workspace.json", "{\"folder\":\"file:///work/My%20Project\"}");
        write("storage/w1/chatSessions/c.json", """
            {"sessionId":"c","requests":[{"timestamp":1781053200000,"message":{"text":"explain"}},\
            {"timestamp":1781053200000,"message":{"text":""}}]}\
            """);

        var events = new CopilotVsCodeSource(root.resolve("storage"), warnings::add).read(WINDOW);

        assertThat(prompts(events)).containsExactly("explain");
        assertThat(events.getFirst().cwd()).isEqualTo("/work/My Project");
    }

    @Test
    void copilotJetBrainsShouldSkipEmptyMessages() throws IOException {
        write(
                "jb/c1/partition-1.jsonl",
                "{\"type\":\"user.message\",\"timestamp\":\"2026-06-10T01:00:00Z\",\"data\":{\"content\":\"\"}}",
                "{\"type\":\"user.message\",\"timestamp\":\"2026-06-10T01:00:00Z\",\"data\":{\"content\":\"hi\"}}");

        var events = new CopilotJetBrainsSource(root.resolve("jb"), warnings::add).read(WINDOW);

        assertThat(prompts(events)).containsExactly("hi");
    }
}
