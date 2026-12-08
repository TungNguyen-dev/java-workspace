package tungnn.tutor.java.tool.hub.plugin.tcmbooktrans;

import java.nio.file.Path;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmEnvConfig;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;

final class TcmLlmClientFactory {

    private static final String ENV_DEFAULT_PROVIDER = "DOCTRANS_TRANSLATOR_PROVIDER";

    private final LlmEnvConfig config;

    TcmLlmClientFactory(Path... configDirs) {
        this.config = LlmEnvConfig.of(configDirs);
    }

    static String providerParamType() {
        return "enum:" + String.join("|", LlmEnvConfig.PROVIDERS);
    }

    String defaultProvider() {
        return config.defaultProvider(ENV_DEFAULT_PROVIDER);
    }

    TranslateEngine defaultEngine() {
        return TranslateEngine.fromEnv(lookup());
    }

    String configHint() {
        return config.configHint();
    }

    UnaryOperator<String> lookup() {
        return config.lookup();
    }
}
