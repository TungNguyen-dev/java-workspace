package tungnn.tutor.java.claude.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClaudeCliOptionsTest {

    @Test
    void shouldUseDefaultsForAnEmptyEnvironment() {
        var options = ClaudeCliOptions.fromEnv(Map.of(), "sonnet");

        assertThat(options.executable()).isEqualTo("claude");
        assertThat(options.model()).isEqualTo("sonnet");
        assertThat(options.effort()).isEqualTo("medium");
        assertThat(options.timeout()).isEqualTo(Duration.ofMinutes(10));
        assertThat(options.workDir()).isDirectory();
    }

    @Test
    void shouldReadEveryVariable() {
        var options = ClaudeCliOptions.fromEnv(
                Map.of(
                        "CLAUDE_CLI_PATH", "/opt/claude",
                        "CLAUDE_CLI_TIMEOUT_SECONDS", "30"),
                "haiku");

        assertThat(options.executable()).isEqualTo("/opt/claude");
        assertThat(options.model()).isEqualTo("haiku");
        assertThat(options.effort()).isEqualTo("medium");
        assertThat(options.timeout()).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void shouldRequireAModel() {
        assertThatThrownBy(() -> ClaudeCliOptions.fromEnv(Map.of(), null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldNameTheBadVariable() {
        assertThatThrownBy(() -> ClaudeCliOptions.fromEnv(Map.of("CLAUDE_CLI_TIMEOUT_SECONDS", "abc"), "sonnet"))
                .hasMessageContaining("CLAUDE_CLI_TIMEOUT_SECONDS");
    }

    @Test
    void shouldOverrideTheModelOnlyWhenGiven() {
        var base = ClaudeCliOptions.fromEnv(Map.of(), "sonnet");

        assertThat(base.withModel("sonnet").model()).isEqualTo("sonnet");
        assertThat(base.withModel(null)).isSameAs(base);
        assertThat(base.withModel(" ")).isSameAs(base);
    }

    @Test
    void shouldOverrideTheEffortOnlyWhenGiven() {
        var base = ClaudeCliOptions.fromEnv(Map.of(), "sonnet");

        assertThat(base.withEffort(" low ").effort()).isEqualTo("low");
        assertThat(base.withEffort(null)).isSameAs(base);
        assertThat(base.withEffort(" ")).isSameAs(base);
    }

    @Test
    void shouldReadTheTurnLimitFromTheEnvironment() {
        assertThat(ClaudeCliOptions.fromEnv(Map.of(), "sonnet").maxTurns()).isNull();
        var options = ClaudeCliOptions.fromEnv(Map.of(ClaudeCliOptions.MAX_TURNS_ENV, " 5 "), "sonnet");
        assertThat(options.maxTurns()).isEqualTo(5);
        assertThat(options.withModel("opus").maxTurns()).isEqualTo(5);
        assertThatThrownBy(() -> ClaudeCliOptions.fromEnv(Map.of(ClaudeCliOptions.MAX_TURNS_ENV, "0"), "sonnet"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(ClaudeCliOptions.MAX_TURNS_ENV);
    }

    @Test
    void shouldGiveASkillItsOwnTimeoutAndTurnLimit() {
        var env = Map.of(ClaudeCliOptions.TIMEOUT_SECONDS_ENV, "30", ClaudeCliOptions.MAX_TURNS_ENV, "1");

        var defaults = ClaudeCliOptions.fromSkillEnv(env::get, "sonnet", "X");
        assertThat(defaults.timeout()).isEqualTo(Duration.ofMinutes(60));
        assertThat(defaults.maxTurns()).isNull();

        var own = ClaudeCliOptions.fromSkillEnv(
                Map.of("X_TIMEOUT_SECONDS", " 90 ", "X_MAX_TURNS", "40")::get, "sonnet", "X");
        assertThat(own.timeout()).isEqualTo(Duration.ofSeconds(90));
        assertThat(own.maxTurns()).isEqualTo(40);
        assertThatThrownBy(() -> ClaudeCliOptions.fromSkillEnv(Map.of("X_TIMEOUT_SECONDS", "soon")::get, "sonnet", "X"))
                .hasMessage("Invalid value for X_TIMEOUT_SECONDS: 'soon'");
    }

    @Test
    void shouldSumTheUsageOfTwoRounds() {
        var earlier = new ClaudeCliResult("a", "tool_use", 0.25, 1, 2, 3, 4, 5, 1, null);
        var latest = new ClaudeCliResult("b", "end_turn", 0.5, 10, 20, 30, 40, 50, 0, "{}");

        assertThat(ClaudeCliResult.sum(latest, earlier))
                .isEqualTo(new ClaudeCliResult("b", "end_turn", 0.75, 11, 22, 33, 44, 55, 0, "{}"));
        assertThat(ClaudeCliResult.sum(ClaudeCliResult.of("b"), earlier).costUsd())
                .isEqualTo(0.25);
        assertThat(ClaudeCliResult.sum(null, earlier)).isSameAs(earlier);
        assertThat(ClaudeCliResult.sum(latest, null)).isSameAs(latest);
    }
}
