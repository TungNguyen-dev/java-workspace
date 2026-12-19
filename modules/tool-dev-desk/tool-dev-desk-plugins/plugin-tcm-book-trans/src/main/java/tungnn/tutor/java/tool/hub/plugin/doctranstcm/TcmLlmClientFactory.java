package tungnn.tutor.java.tool.hub.plugin.doctranstcm;

import java.nio.file.Path;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.config.source.LlmEnvConfig;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;

final class TcmLlmClientFactory {

  private final LlmEnvConfig config;

  TcmLlmClientFactory(Path... configDirs) {
    this.config = LlmEnvConfig.of(configDirs);
  }

  LlmSettings defaultSettings() {
    return config.defaultSettingsOrNull(ChatSpecUtils.ENV_DEV_DESK_DEFAULT);
  }

  String configHint() {
    return config.configHint();
  }

  UnaryOperator<String> lookup() {
    return config.lookup();
  }
}
