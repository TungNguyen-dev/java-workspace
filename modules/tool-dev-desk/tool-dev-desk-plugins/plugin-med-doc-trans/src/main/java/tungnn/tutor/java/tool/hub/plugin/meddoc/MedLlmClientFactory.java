package tungnn.tutor.java.tool.hub.plugin.meddoc;

import java.nio.file.Path;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmEnvConfig;

final class MedLlmClientFactory {

    private static final String ENV_DEFAULT_PROVIDER = "DOCTRANS_TRANSLATOR_PROVIDER";

    private final LlmEnvConfig config;

    MedLlmClientFactory(Path... configDirs) {
        this.config = LlmEnvConfig.of(configDirs);
    }

    static String providerParamType() {
        return "enum:" + String.join("|", LlmEnvConfig.PROVIDERS);
    }

    String defaultProvider() {
        return config.defaultProvider(ENV_DEFAULT_PROVIDER);
    }

    String configHint() {
        return config.configHint();
    }

    UnaryOperator<String> lookup() {
        return config.lookup();
    }
}
