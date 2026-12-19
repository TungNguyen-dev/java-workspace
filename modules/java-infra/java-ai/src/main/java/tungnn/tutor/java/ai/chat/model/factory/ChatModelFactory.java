package tungnn.tutor.java.ai.chat.model.factory;

import org.springframework.ai.chat.model.ChatModel;
import tungnn.tutor.java.ai.config.LlmClientProperties;

@FunctionalInterface
public interface ChatModelFactory {
    ChatModel create(LlmClientProperties properties);
}
