package tungnn.tutor.java.tool.llm;

import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmProvider;

public record LlmChoice(String provider, String model, String effort, Double temperature) {

    public static LlmChoice of(LlmSettings settings) {
        if (settings == null) {
            return null;
        }
        return new LlmChoice(
                settings.provider().cliName(),
                settings.model().key(),
                settings.effort() == null ? null : settings.effort().key(),
                settings.temperature());
    }

    public static LlmChoice resolve(
            String provider, String model, String effort, String temperature, LlmChoice fallback) {
        var base = fallback == null ? null : fallback.toSettings();
        return of(LlmSettings.resolve(provider, model, effort, temperature, base));
    }

    public static LlmChoice fromEnv(UnaryOperator<String> env, String prefix) {
        return of(LlmSettings.fromEnv(env, prefix));
    }

    public LlmSettings toSettings() {
        return LlmSettings.of(provider, model, effort, temperature == null ? null : temperature.toString());
    }

    public boolean isEngine() {
        return LlmProvider.from(provider).isEngine();
    }

    public boolean isClaudeSkill() {
        return LlmProvider.from(provider) == LlmProvider.CLAUDE_SKILL;
    }

    @Override
    public String toString() {
        return toSettings().toString();
    }
}
