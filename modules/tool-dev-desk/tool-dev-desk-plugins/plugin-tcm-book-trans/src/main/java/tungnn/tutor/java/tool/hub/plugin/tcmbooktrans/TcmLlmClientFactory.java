package tungnn.tutor.java.tool.hub.plugin.tcmbooktrans;

import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmEnvConfig;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;

final class TcmLlmClientFactory {

    private static final String ENV_DEFAULT_MODEL = "DEV_DESK_DEFAULT_MODEL";
    private static final List<String> IGNORED_ENV = List.of("DOCTRANS_TRANSLATOR_MODEL", "DOCTRANS_TRANSLATOR_PROVIDER");

    private final LlmEnvConfig config;

    TcmLlmClientFactory(Path... configDirs) {
        this.config = LlmEnvConfig.of(configDirs);
    }

    String defaultModel() {
        return config.defaultSpec(
                ENV_DEFAULT_MODEL, IGNORED_ENV, spec -> TranslateEngine.claudeSpec(spec) != null);
    }

    String configHint() {
        return config.configHint();
    }

    UnaryOperator<String> lookup() {
        return config.lookup();
    }
}
