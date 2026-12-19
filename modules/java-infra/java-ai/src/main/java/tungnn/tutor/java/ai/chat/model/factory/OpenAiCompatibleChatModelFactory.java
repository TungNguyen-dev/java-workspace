package tungnn.tutor.java.ai.chat.model.factory;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import tungnn.tutor.java.ai.config.LlmClientProperties;

public final class OpenAiCompatibleChatModelFactory implements ChatModelFactory {
    @Override
    public ChatModel create(LlmClientProperties properties) {
        var builder = ChatModelUtils.commonOptions(OpenAiChatOptions.builder(), properties)
                .baseUrl(properties.baseUrl().orElse(null))
                .apiKey(properties.apiKey().orElse(null))
                .timeout(properties.timeout())
                .maxRetries(properties.maxRetries());
        if (properties.effort() != null) {
            builder.reasoningEffort(properties.effort().key());
        }
        return OpenAiChatModel.builder().options(builder.build()).build();
    }
}
