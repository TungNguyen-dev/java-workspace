package tungnn.tutor.java.claude.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeCliTest {

    @TempDir
    Path dir;

    @BeforeEach
    void requirePosix() {
        assumeTrue(!System.getProperty("os.name").toLowerCase().contains("win"));
    }

    private ClaudeCliOptions stub(String body, Duration timeout) throws IOException {
        var script = dir.resolve("claude-stub.sh");
        Files.writeString(script, "#!/bin/sh\n" + body + "\n");
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new ClaudeCliOptions(script.toString(), "opus", "high", timeout, dir);
    }

    private static ClaudeCliResult runSkill(
            String skill, String prompt, String system, java.nio.file.Path workDir, ClaudeCliOptions options) {
        return ClaudeCliSkill.run(ClaudeCliSkillRequest.of(skill, prompt, system, workDir), options);
    }

    @Test
    void shouldReturnTheResultAndPassPromptsThroughFileAndStdin() throws IOException {
        var options = stub("""
            cat > "%s/stdin.txt"
            for a in "$@"; do last="$prev"; prev="$a"; if [ "$last" = "--system-prompt-file" ]; then cp "$a" "%s/system.txt"; fi; done
            echo '{"type":"result","subtype":"success","is_error":false,"result":"xin chao","stop_reason":"end_turn","total_cost_usd":0.5,"usage":{"input_tokens":3,"output_tokens":4,"cache_read_input_tokens":5,"cache_creation_input_tokens":6,"output_tokens_details":{"thinking_tokens":7}}}'
            """.formatted(dir, dir), Duration.ofSeconds(20));

        var result = ClaudeCliChat.ask("SYSTEM", "USER", options);

        assertThat(result.text()).isEqualTo("xin chao");
        assertThat(result.stopReason()).isEqualTo("end_turn");
        assertThat(result.costUsd()).isEqualTo(0.5);
        assertThat(result.inputTokens()).isEqualTo(3);
        assertThat(result.outputTokens()).isEqualTo(4);
        assertThat(result.cacheReadTokens()).isEqualTo(5);
        assertThat(result.cacheCreationTokens()).isEqualTo(6);
        assertThat(result.thinkingTokens()).isEqualTo(7);
        assertThat(Files.readString(dir.resolve("stdin.txt"))).isEqualTo("USER");
        assertThat(Files.readString(dir.resolve("system.txt"))).isEqualTo("SYSTEM");
    }

    @Test
    void shouldNotPassTheApiSettingsToTheClaudeProcess() throws IOException {
        var options = stub("""
            cat >/dev/null
            printf '%%s,%%s,%%s' "${ANTHROPIC_API_KEY-unset}" "${ANTHROPIC_AUTH_TOKEN-unset}" \\
                "${ANTHROPIC_BASE_URL-unset}" > "%s/env.txt"
            echo '{"type":"result","subtype":"success","is_error":false,"result":"ok"}'
            """.formatted(dir), Duration.ofSeconds(20));
        var names = new String[] {"ANTHROPIC_API_KEY", "ANTHROPIC_AUTH_TOKEN", "ANTHROPIC_BASE_URL"};
        assertThat(names).allSatisfy(name -> assertThat(System.getenv(name)).isNotBlank());

        ClaudeCliChat.ask("s", "u", options);
        assertThat(dir.resolve("env.txt")).content().isEqualTo("unset,unset,unset");

        Files.delete(dir.resolve("env.txt"));
        ClaudeCliChat.stream(ClaudeCliRequest.of("s", "u"), options, text -> {});
        assertThat(dir.resolve("env.txt")).content().isEqualTo("unset,unset,unset");

        assertThat(names).allSatisfy(name -> assertThat(System.getenv(name)).isNotBlank());
    }

    @Test
    void shouldTolerateMissingNullAndTrailingContentInTheOutput() {
        var result = ClaudeCliProcess.parse(
                "{\"result\":\"ok\",\"stop_reason\":null,\"total_cost_usd\":null}\ntrailing text");

        assertThat(result).isEqualTo(ClaudeCliResult.of("ok"));
        assertThatThrownBy(() -> ClaudeCliProcess.parse("not json"))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("unreadable output");
        assertThatThrownBy(() -> ClaudeCliProcess.parse(""))
                .isInstanceOf(ClaudeCliFailure.class)
                .hasMessageContaining("empty result");
    }

    @Test
    void shouldRunASkillWithToolsInTheGivenDirectory() throws IOException {
        var options = stub("""
            cat > "%s/stdin.txt"
            pwd -P > "%s/pwd.txt"
            printf '%%s\\n' "$@" > "%s/args.txt"
            for a in "$@"; do if [ "$prev" = "--append-system-prompt-file" ]; then cp "$a" "%s/system.txt"; fi; prev="$a"; done
            echo '{"subtype":"success","is_error":false,"result":"done","stop_reason":"end_turn","permission_denials":[{"tool_name":"Bash"}]}'
            """.formatted(dir, dir, dir, dir), Duration.ofSeconds(20));
        var workDir = Files.createDirectory(dir.resolve("work"));

        var result = runSkill("my-skill", "file.md", "SKILL", workDir, options);

        assertThat(result.text()).isEqualTo("done");
        assertThat(result.permissionDenials()).isEqualTo(1);
        assertThat(Files.readString(dir.resolve("stdin.txt"))).isEqualTo("/my-skill file.md");
        assertThat(Files.readString(dir.resolve("system.txt"))).isEqualTo("SKILL");
        assertThat(Files.readString(dir.resolve("pwd.txt")).strip())
                .isEqualTo(workDir.toRealPath().toString());
        assertThat(Files.readAllLines(dir.resolve("args.txt")))
                .containsSubsequence("--setting-sources", "user", "--permission-mode", "acceptEdits", "--allowedTools")
                .contains("--strict-mcp-config", "--effort")
                .doesNotContain("--disable-slash-commands", "--tools");
    }

    @Test
    void shouldPrefixThePromptWithTheSkillName() {
        assertThat(ClaudeCliSkill.prompt("my-skill", "file.md")).isEqualTo("/my-skill file.md");
        assertThat(ClaudeCliSkill.prompt(" /my-skill ", "file.md")).isEqualTo("/my-skill file.md");
        assertThat(ClaudeCliSkill.prompt(null, "plain")).isEqualTo("plain");
        assertThat(ClaudeCliSkill.prompt(" ", "plain")).isEqualTo("plain");
        assertThatThrownBy(() -> ClaudeCliSkill.prompt("my skill", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ClaudeCliSkill.prompt("/", "x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldPassTheTurnLimitOnlyWhenSet() throws IOException {
        var options = stub("""
            cat >/dev/null
            printf '%%s\\n' "$@" > "%s/args.txt"
            echo '{"subtype":"success","is_error":false,"result":"ok"}'
            """.formatted(dir), Duration.ofSeconds(20));

        ClaudeCliChat.ask("s", "u", options);
        assertThat(Files.readAllLines(dir.resolve("args.txt"))).doesNotContain("--max-turns");

        ClaudeCliChat.ask("s", "u", options.withMaxTurns(3));
        assertThat(Files.readAllLines(dir.resolve("args.txt"))).containsSubsequence("--max-turns", "3");

        runSkill("skill", "", null, dir, options.withMaxTurns(40));
        assertThat(Files.readAllLines(dir.resolve("args.txt"))).containsSubsequence("--max-turns", "40");
    }

    @Test
    void shouldKeepTheCostWhenTheTurnLimitStopsTheRun() throws IOException {
        var options = stub(
                "cat >/dev/null; echo '{\"type\":\"result\",\"subtype\":\"error_max_turns\",\"is_error\":true,"
                        + "\"total_cost_usd\":0.25,\"errors\":[\"Reached maximum number of turns (1)\"]}'; exit 1",
                Duration.ofSeconds(20));

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOfSatisfying(ClaudeCliFailure.class, e -> {
                    assertThat(e.getMessage()).contains("error_max_turns", "Reached maximum number of turns (1)");
                    assertThat(e.partialResult().costUsd()).isEqualTo(0.25);
                });
    }

    @Test
    void shouldFailOnAnErrorResult() throws IOException {
        var options = stub(
                "cat >/dev/null; echo '{\"subtype\":\"success\",\"is_error\":true,\"result\":\"usage"
                        + " limit\",\"api_error_status\":429}'",
                Duration.ofSeconds(20));

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("usage limit");
    }

    @Test
    void shouldFailOnTruncation() throws IOException {
        var options = stub(
                "cat >/dev/null; echo"
                        + " '{\"subtype\":\"success\",\"is_error\":false,\"result\":\"cut\",\"stop_reason\":\"max_tokens\"}'",
                Duration.ofSeconds(20));

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("max_tokens");
    }

    @Test
    void shouldKeepTheUsageOfAFailedCall() {
        var json = "{\"subtype\":\"success\",\"is_error\":false,\"result\":\"cut\",\"stop_reason\":\"max_tokens\","
                + "\"total_cost_usd\":0.02,\"usage\":{\"input_tokens\":10,\"output_tokens\":300}}";

        assertThatThrownBy(() -> ClaudeCliProcess.parse(json)).isInstanceOfSatisfying(ClaudeCliFailure.class, e -> {
            assertThat(e.partialResult().outputTokens()).isEqualTo(300);
            assertThat(e.partialResult().costUsd()).isEqualTo(0.02);
        });
    }

    @Test
    void shouldFailOnANonZeroExit() throws IOException {
        var options = stub("cat >/dev/null; echo boom >&2; exit 3", Duration.ofSeconds(20));

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("code 3")
                .hasMessageContaining("boom");
    }

    @Test
    void shouldExplainANonZeroExitWithAJsonResult() throws IOException {
        var options = stub(
                "cat >/dev/null; echo '{\"subtype\":\"error_during_execution\",\"result\":\"You have hit your usage"
                        + " limit\",\"api_error_status\":429}'; exit 1",
                Duration.ofSeconds(20));

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("code 1")
                .hasMessageContaining("api_status=429")
                .hasMessageContaining("You have hit your usage limit");
    }

    @Test
    void shouldTimeOutWhenTheCliNeverReadsAHugePrompt() throws IOException {
        var options = stub("exec sleep 30", Duration.ofSeconds(2));
        var huge = "x".repeat(4_000_000);

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", huge, options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("timed out");
    }

    @Test
    void shouldKillTheProcessOnTimeout() throws IOException {
        var options = stub("sleep 30", Duration.ofSeconds(1));

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("timed out");
    }

    @Test
    void shouldExplainAMissingExecutable() {
        var options =
                new ClaudeCliOptions(dir.resolve("missing").toString(), "opus", "high", Duration.ofSeconds(5), dir);

        assertThatThrownBy(() -> ClaudeCliChat.ask("s", "u", options))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining(ClaudeCliOptions.PATH_ENV);
    }

    @Test
    void shouldStartASessionThenResumeItWithoutDisablingPersistence() throws IOException {
        var options = stub("""
            cat >/dev/null
            printf '%%s\\n' "$@" > "%s/args-$(ls %s | grep -c '^args-').txt"
            echo '{"subtype":"success","is_error":false,"result":"ok","stop_reason":"end_turn"}'
            """.formatted(dir, dir), Duration.ofSeconds(20));
        var id = java.util.UUID.randomUUID().toString();

        ClaudeCliSession.turn("SYSTEM", "one", id, false, options);
        ClaudeCliSession.turn("SYSTEM", "two", id, true, options);

        var first = Files.readAllLines(dir.resolve("args-0.txt"));
        var second = Files.readAllLines(dir.resolve("args-1.txt"));
        assertThat(first)
                .containsSubsequence("--session-id", id)
                .doesNotContain("--resume", "--no-session-persistence");
        assertThat(second)
                .containsSubsequence("--resume", id)
                .doesNotContain("--session-id", "--no-session-persistence");
    }

    @Test
    void shouldUseANewSessionIdAfterARestart() throws IOException {
        var options = stub("""
            cat >/dev/null
            printf '%%s\\n' "$@" > "%s/args-$(ls %s | grep -c '^args-').txt"
            echo '{"subtype":"success","is_error":false,"result":"ok","stop_reason":"end_turn"}'
            """.formatted(dir, dir), Duration.ofSeconds(20));
        try (var session = new ClaudeCliSession(options, "SYSTEM")) {
            var firstId = session.sessionId();
            session.send("one");
            session.send("two");
            session.restart();
            session.send("three");

            assertThat(session.sessionId()).isNotEqualTo(firstId);
            assertThat(Files.readAllLines(dir.resolve("args-1.txt"))).containsSubsequence("--resume", firstId);
            assertThat(Files.readAllLines(dir.resolve("args-2.txt")))
                    .containsSubsequence("--session-id", session.sessionId());
        }
    }

    @Test
    void shouldUseANewSessionIdWhenTheFirstTurnFails() throws IOException {
        var options = stub("""
            cat >/dev/null
            printf '%%s\\n' "$@" > "%s/args-$(ls %s | grep -c '^args-').txt"
            exit 1
            """.formatted(dir, dir), Duration.ofSeconds(20));
        try (var session = new ClaudeCliSession(options, "SYSTEM")) {
            var firstId = session.sessionId();

            assertThatThrownBy(() -> session.send("one")).isInstanceOf(RuntimeException.class);

            assertThat(session.sessionId()).isNotEqualTo(firstId);
            assertThatThrownBy(() -> session.send("again")).isInstanceOf(RuntimeException.class);
            assertThat(Files.readAllLines(dir.resolve("args-1.txt")))
                    .containsSubsequence("--session-id")
                    .doesNotContain(firstId);
        }
    }

    @Test
    void shouldReadTheStructuredOutputAndPassTheSchema() throws IOException {
        var options = stub("""
            echo "$@" > "%s/args.txt"
            cat > /dev/null
            echo '{"type":"result","subtype":"success","is_error":false,"stop_reason":"tool_use","result":"{\\"answer\\":\\"hi\\"}","structured_output":{"answer":"hi"},"usage":{"input_tokens":1,"output_tokens":2}}'
            """.formatted(dir), Duration.ofSeconds(20));

        var result = ClaudeCliChat.ask(new ClaudeCliRequest("S", "U", "{\"type\":\"object\"}"), options);

        assertThat(result.structuredOutput()).isEqualTo("{\"answer\":\"hi\"}");
        assertThat(Files.readString(dir.resolve("args.txt"))).contains("--json-schema {\"type\":\"object\"}");
    }

    @Test
    void shouldAcceptAnEmptyResultWhenThereIsAStructuredOutput() {
        var result = ClaudeCliProcess.parse(
                "{\"type\":\"result\",\"subtype\":\"success\",\"result\":\"\",\"structured_output\":{\"a\":1}}");

        assertThat(result.structuredOutput()).isEqualTo("{\"a\":1}");
    }

    @Test
    void shouldStreamTheTextDeltasThenReturnTheResult() throws IOException {
        var options = stub("""
            cat > /dev/null
            echo '{"type":"system","subtype":"init"}'
            echo '{"type":"stream_event","event":{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"1 2 "}}}'
            echo '{"type":"stream_event","event":{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"3"}}}'
            echo '{"type":"assistant","message":{"content":[{"type":"text","text":"1 2 3"}]}}'
            echo '{"stop_reason":"end_turn","total_cost_usd":0.25,"usage":{"input_tokens":3,"output_tokens":4},"is_error":false,"subtype":"success","result":"1 2 3","type":"result"}'
            """, Duration.ofSeconds(20));
        var chunks = new java.util.ArrayList<String>();

        var result = ClaudeCliChat.stream(ClaudeCliRequest.of("S", "U"), options, chunks::add);

        assertThat(chunks).containsExactly("1 2 ", "3");
        assertThat(result.text()).isEqualTo("1 2 3");
        assertThat(result.costUsd()).isEqualTo(0.25);
        assertThat(result.outputTokens()).isEqualTo(4);
    }

    @Test
    void shouldFailTheStreamWhenThereIsNoResult() throws IOException {
        var options = stub("cat > /dev/null\necho '{\"type\":\"system\"}'", Duration.ofSeconds(20));

        assertThatThrownBy(() -> ClaudeCliChat.stream(ClaudeCliRequest.of(null, "U"), options, text -> {}))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("without a result");
    }

    @Test
    void shouldKillTheStreamAfterTheTimeout() throws IOException {
        var options = stub("cat > /dev/null\nsleep 30", Duration.ofMillis(500));

        assertThatThrownBy(() -> ClaudeCliChat.stream(ClaudeCliRequest.of(null, "U"), options, text -> {}))
                .isInstanceOf(ClaudeCliException.class)
                .hasMessageContaining("timed out");
    }
}
