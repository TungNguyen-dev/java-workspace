package tungnn.tutor.java.ai.model.factory;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.provider.ProviderExtraKeys;

public final class GoogleGenAiChatModelFactory implements ChatModelFactory {
    private static Client createClient(LlmClientProperties properties) {
        var timeoutMillis = (int) Math.min(properties.timeout().toMillis(), Integer.MAX_VALUE);
        var httpOptions = HttpOptions.builder().timeout(timeoutMillis);
        properties.baseUrl().ifPresent(httpOptions::baseUrl);
        var client = Client.builder().httpOptions(httpOptions.build());
        if (properties.vertexAi()) {
            client.vertexAI(true).project(properties.extra(ProviderExtraKeys.PROJECT));
            var location = properties.extra(ProviderExtraKeys.LOCATION);
            if (location != null) {
                client.location(location);
            }
        } else {
            client.apiKey(properties.apiKey().orElse(null));
        }
        return client.build();
    }

    @Override
    public ChatModel create(LlmClientProperties properties) {
        var builder = ChatModelUtils.commonOptions(GoogleGenAiChatOptions.builder(), properties);
        if (properties.effort() != null) {
            builder.thinkingLevel(
                    GoogleGenAiThinkingLevel.valueOf(properties.effort().name()));
        }
        var options = builder.build();
        return GoogleGenAiChatModel.builder()
                .genAiClient(createClient(properties))
                .options(options)
                .retryTemplate(HttpUtils.retryTemplate(properties.maxRetries()))
                .build();
    }
}
