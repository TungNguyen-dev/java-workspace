package tungnn.tutor.java.tool.llm;

import tungnn.tutor.java.ai.config.LlmSettings;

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

    public LlmSettings toSettings() {
        return LlmSettings.of(provider, model, effort, temperature == null ? null : temperature.toString());
    }

    @Override
    public String toString() {
        return toSettings().toString();
    }
}
