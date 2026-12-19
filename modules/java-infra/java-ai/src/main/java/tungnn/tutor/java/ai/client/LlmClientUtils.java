package tungnn.tutor.java.ai.client;

import java.util.function.UnaryOperator;
import org.springframework.ai.chat.model.ChatModel;
import tungnn.tutor.java.ai.advisor.LlmTimingAdvisor;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.model.factory.ChatModelUtils;
import tungnn.tutor.java.ai.provider.LlmProvider;

public final class LlmClientUtils {
  private LlmClientUtils() {
    throw new UnsupportedOperationException("cannot instantiate utility class");
  }

  public static LlmClient create(LlmClientProperties properties) {
    return of(ChatModelUtils.create(properties), properties.provider());
  }

  public static LlmClient create(LlmSettings settings, UnaryOperator<String> env) {
    return create(LlmClientProperties.fromEnv(settings, env));
  }

  public static LlmClient of(ChatModel chatModel, LlmProvider provider) {
    return new SpringAiLlmClient(chatModel, provider);
  }
}
