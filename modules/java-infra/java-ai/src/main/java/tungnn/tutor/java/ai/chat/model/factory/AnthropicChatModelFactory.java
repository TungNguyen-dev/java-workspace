package tungnn.tutor.java.ai.chat.model.factory;

import com.anthropic.models.messages.OutputConfig;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.model.ChatModel;
import tungnn.tutor.java.ai.config.LlmClientProperties;

public final class AnthropicChatModelFactory implements ChatModelFactory {
    static final int DEFAULT_MAX_TOKENS = 4096;

    @Override
    public ChatModel create(LlmClientProperties properties) {
        var maxTokens = properties.maxTokens() != null ? properties.maxTokens() : DEFAULT_MAX_TOKENS;
        var builder = ChatModelUtils.commonOptions(AnthropicChatOptions.builder(), properties)
                .baseUrl(properties.baseUrl().orElse(null))
                .apiKey(properties.apiKey().orElse(null))
                .maxTokens(maxTokens)
                .timeout(properties.timeout())
                .maxRetries(properties.maxRetries());
        if (properties.effort() != null) {
            builder.effort(OutputConfig.Effort.of(properties.effort().key()));
        }
        return AnthropicChatModel.builder().options(builder.build()).build();
    }
}
