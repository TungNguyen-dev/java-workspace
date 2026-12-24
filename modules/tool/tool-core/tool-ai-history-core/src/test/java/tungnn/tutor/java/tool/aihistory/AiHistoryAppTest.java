package tungnn.tutor.java.tool.aihistory;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.jackson.JsonMapperUtils;

class AiHistoryAppTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-10T10:00:00Z"), ZoneId.of("Asia/Saigon"));

    @TempDir
    Path home;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();
    private TextChat chat = (system, user) -> "Sửa parser";

    private int run(String... args) {
        out.reset();
        err.reset();
        return AiHistoryApp.run(
                args,
                Map.of("HOME", home.toString()),
                CLOCK,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8),
                spec -> chat);
    }

    private String output() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private void writeSession(String... lines) throws IOException {
        var dir = Files.createDirectories(home.resolve(".claude/projects/demo"));
        Files.write(dir.resolve("s1.jsonl"), java.util.List.of(lines));
    }

    private static String prompt(String time, String text) {
        return """
            {"type":"user","sessionId":"s1","timestamp":"%s","cwd":"/work/demo","gitBranch":"main",\
            "message":{"role":"user","content":"%s"}}\
            """.formatted(time, text);
    }

    private static String edit(String time, String path) {
        return """
            {"type":"assistant","sessionId":"s1","timestamp":"%s","cwd":"/work/demo","message":{"model":"m1",\
            "content":[{"type":"tool_use","name":"Edit","input":{"file_path":"%s"}}]}}\
            """.formatted(time, path);
    }

    @Test
    void shouldRenderWorkBlocksAsMarkdown() throws IOException {
        writeSession(
                prompt("2026-06-10T02:00:00Z", "fix the parser"),
                edit("2026-06-10T02:05:00Z", "/work/demo/src/Parser.java"));

        assertThat(run()).isZero();

        assertThat(output())
                .contains("## 2026-06-10")
                .contains("09:00–09:05 · claude · demo (main) — fix the parser [1 prompt(s)]")
                .contains("files: src/Parser.java");
    }

    @Test
    void shouldRenderJsonWithSummary() throws IOException {
        writeSession(prompt("2026-06-10T02:00:00Z", "fix the parser"));

        assertThat(run("--format", "json", "--provider", "claude-chat", "--model", "claude-sonnet-5.6"))
                .isZero();

        var block = JsonMapperUtils.createJsonMapper().readTree(output()).get(0);
        assertThat(block.path("summary").stringValue()).isEqualTo("Sửa parser");
        assertThat(block.path("start").stringValue()).isEqualTo("2026-06-10T09:00:00+07:00");
    }

    @Test
    void shouldKeepTheReportWhenTheLlmFails() throws IOException {
        writeSession(prompt("2026-06-10T02:00:00Z", "fix the parser"));
        chat = (system, user) -> {
            throw new IllegalStateException("boom");
        };

        assertThat(run("--provider", "claude-chat", "--model", "claude-sonnet-5.6"))
                .isZero();

        assertThat(output()).contains("fix the parser");
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("[WARN] Cannot summarize demo: boom");
    }

    @Test
    void shouldSendOnlyRedactedPromptsToTheLlm() throws IOException {
        writeSession(prompt("2026-06-10T02:00:00Z", "use token=abc123secret please"));
        var sent = new StringBuilder();
        chat = (system, user) -> {
            sent.append(user);
            return "ok";
        };

        assertThat(run("--provider", "claude-chat", "--model", "claude-sonnet-5.6"))
                .isZero();

        assertThat(sent).contains("token=[redacted]").doesNotContain("abc123secret");
    }

    @Test
    void shouldFilterBySinceAndExcludedDirectory() throws IOException {
        writeSession(prompt("2026-06-10T02:00:00Z", "early"), prompt("2026-06-10T05:00:00Z", "late"));

        assertThat(run("--since", "11:00")).isZero();
        assertThat(output()).contains("late").doesNotContain("early");

        assertThat(run("--exclude-cwd", "/work")).isZero();
        assertThat(output()).contains("No AI tool activity");
    }

    @Test
    void shouldRejectBadArguments() {
        assertThat(run("--nope", "1")).isEqualTo(2);
        assertThat(run("--date", "today")).isEqualTo(2);
        assertThat(run("--date", "2026-06-10", "--since", "11:00")).isEqualTo(2);
        assertThat(run("--format", "xml")).isEqualTo(2);
        assertThat(run("--gap")).isEqualTo(2);
    }
}
