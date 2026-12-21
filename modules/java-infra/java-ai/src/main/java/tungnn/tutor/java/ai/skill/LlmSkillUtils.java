package tungnn.tutor.java.ai.skill;

import java.time.Duration;
import java.util.Objects;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSkill;
import tungnn.tutor.java.claude.cli.ClaudeCliSkillRequest;

public final class LlmSkillUtils {

    public static final String COMMAND_FORMAT = ClaudeCliSkill.COMMAND_FORMAT;

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(60);

    private LlmSkillUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static LlmSkillClient create(LlmSettings settings, UnaryOperator<String> env, String envPrefix) {
        Objects.requireNonNull(settings, "settings must not be null");
        if (settings.provider() != LlmProvider.CLAUDE_SKILL) {
            throw new IllegalArgumentException(settings.provider().cliName()
                    + " cannot run a skill, expected "
                    + LlmProvider.CLAUDE_SKILL.cliName());
        }
        var options = options(settings, env, envPrefix);
        return new LlmSkillClient() {
            @Override
            public LlmSkillResult run(LlmSkillRequest request) {
                return LlmSkillUtils.run(request, options);
            }

            @Override
            public String model() {
                return options.model();
            }

            @Override
            public String effort() {
                return options.effort();
            }
        };
    }

    public static String name(String raw) {
        return ClaudeCliSkill.name(raw);
    }

    private static ClaudeCliOptions options(LlmSettings settings, UnaryOperator<String> env, String envPrefix) {
        var maxTurnsEnv = envPrefix + "_MAX_TURNS";
        // the generic turn limit is meant for single answers and would cut a skill run short
        return ClaudeCliOptions.fromEnv(
                        name -> ClaudeCliOptions.MAX_TURNS_ENV.equals(name) ? null : env.apply(name),
                        settings.modelId())
                .withEffort(settings.effort() == null ? null : settings.effort().key())
                .withTimeout(timeout(env, envPrefix + "_TIMEOUT_SECONDS"))
                .withMaxTurns(ClaudeCliOptions.parseMaxTurns(maxTurnsEnv, env.apply(maxTurnsEnv)));
    }

    private static LlmSkillResult run(LlmSkillRequest request, ClaudeCliOptions options) {
        var cliRequest =
                ClaudeCliSkillRequest.of(request.skill(), request.prompt(), request.systemPrompt(), request.workDir());
        try {
            return resultOf(ClaudeCliSkill.run(cliRequest, options));
        } catch (ClaudeCliFailure e) {
            throw new LlmSkillFailure(e.getMessage(), resultOf(e.partialResult()), e);
        }
    }

    private static LlmSkillResult resultOf(ClaudeCliResult cli) {
        return new LlmSkillResult(
                cli.text(),
                cli.costUsd(),
                cli.inputTokens() + cli.cacheReadTokens() + cli.cacheCreationTokens(),
                cli.outputTokens(),
                cli.permissionDenials());
    }

    private static Duration timeout(UnaryOperator<String> env, String name) {
        var raw = env.apply(name);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_TIMEOUT;
        }
        try {
            return Duration.ofSeconds(Long.parseLong(raw.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid value for " + name + ": '" + raw + "'", e);
        }
    }
}
