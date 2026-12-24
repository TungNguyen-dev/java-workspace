package tungnn.tutor.java.tool.hub.plugin.doctranstcm;

import java.nio.file.Path;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.llm.LlmEnv;

final class TcmLlmClientFactory {

    private final LlmEnv config;

    TcmLlmClientFactory(Path... configDirs) {
        this.config = LlmEnv.of(configDirs);
    }

    LlmChoice defaultSettings() {
        return config.defaultChoiceOrNull(ChatSpecUtils.ENV_DEV_DESK_DEFAULT);
    }

    String configHint() {
        return config.configHint();
    }

    UnaryOperator<String> lookup() {
        return config.lookup();
    }
}
