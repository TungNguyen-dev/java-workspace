package tungnn.tutor.java.ai.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.config.LlmSettings;

class LlmSkillUtilsTest {

    private static final LlmSettings SKILL = LlmSettings.of("claude-skill", "claude-opus-5.5", null, null);

    @TempDir
    Path dir;

    private String stub(String answer) throws IOException {
        assumeTrue(!System.getProperty("os.name").toLowerCase().contains("win"));
        var script = dir.resolve("claude-stub.sh");
        Files.writeString(script, """
            #!/bin/sh
            cat > "%s/prompt.txt"
            echo '%s'
            """.formatted(dir, answer));
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        return script.toString();
    }

    private LlmSkillRequest request(String skill) {
        return new LlmSkillRequest(skill, "translate it", null, dir);
    }

    @Test
    void shouldPrefixThePromptWithTheSkillName() throws IOException {
        var env = Map.of(
                "CLAUDE_CLI_PATH",
                stub("{\"subtype\":\"success\",\"result\":\"done\",\"total_cost_usd\":0.5,"
                        + "\"usage\":{\"input_tokens\":1,\"cache_read_input_tokens\":2,"
                        + "\"output_tokens\":3}}"));

        var result = LlmSkillUtils.create(SKILL, env::get, "X").run(request("my-skill"));

        assertThat(dir.resolve("prompt.txt")).content().isEqualTo("/my-skill translate it");
        assertThat(result).isEqualTo(new LlmSkillResult("done", 0.5, 3, 3, 0));
    }

    @Test
    void shouldKeepTheSpentCostOfAFailedRun() throws IOException {
        var env = Map.of("CLAUDE_CLI_PATH", stub("{\"subtype\":\"error_max_turns\",\"total_cost_usd\":0.25}"));
        var client = LlmSkillUtils.create(SKILL, env::get, "X");

        assertThatThrownBy(() -> client.run(request("my-skill")))
                .isInstanceOfSatisfying(
                        LlmSkillFailure.class,
                        failure -> assertThat(failure.partialResult().costUsd()).isEqualTo(0.25));
    }

    @Test
    void shouldUseTheMediumEffortByDefault() {
        var client = LlmSkillUtils.create(SKILL, Map.<String, String>of()::get, "X");

        assertThat(client.effort()).isEqualTo("medium");
        assertThat(client.model()).isEqualTo(SKILL.modelId());
    }

    @Test
    void shouldRejectAProviderThatCannotRunASkill() {
        var chat = LlmSettings.of("claude-chat", "claude-opus-5.5", null, null);

        assertThatThrownBy(() -> LlmSkillUtils.create(chat, Map.<String, String>of()::get, "X"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot run a skill");
    }

    @Test
    void shouldRejectABadTimeoutAndTurnLimit() {
        for (var variable : new String[] {"X_TIMEOUT_SECONDS", "X_MAX_TURNS"}) {
            var env = Map.of(variable, "soon");

            assertThatThrownBy(() -> LlmSkillUtils.create(SKILL, env::get, "X")).hasMessageContaining(variable);
        }
    }
}
