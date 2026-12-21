package tungnn.tutor.java.tool.llm;

import java.nio.file.Path;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.source.LlmEnvConfig;

public final class LlmEnv {

    private final LlmEnvConfig config;

    private LlmEnv(LlmEnvConfig config) {
        this.config = config;
    }

    public static LlmEnv of(Path... configDirs) {
        return new LlmEnv(LlmEnvConfig.of(configDirs));
    }

    public UnaryOperator<String> lookup() {
        return config.lookup();
    }

    public String configHint() {
        return config.configHint();
    }

    public LlmChoice defaultChoiceOrNull(String prefix) {
        return LlmChoice.of(config.defaultSettingsOrNull(prefix));
    }

    public LlmChoice requireChoice(
            String defaultPrefix, String provider, String model, String effort, String temperature) {
        return LlmChoice.of(config.requireSettings(defaultPrefix, provider, model, effort, temperature));
    }
}
