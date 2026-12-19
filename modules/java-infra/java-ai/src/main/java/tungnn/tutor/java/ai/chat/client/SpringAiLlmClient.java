package tungnn.tutor.java.ai.chat.client;

import java.util.Objects;
import java.util.Optional;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.core.lib.string.StringUtils;

public final class SpringAiLlmClient implements LlmClient {
    private final LlmProvider provider;
    private final ChatModel chatModel;
    private final ChatClient chatClient;

    public SpringAiLlmClient(ChatModel chatModel, LlmProvider provider) {
        this.chatModel = Objects.requireNonNull(chatModel, "chatModel must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(new LlmTimingAdvisor(provider + ":" + model().orElse("unknown")))
                .build();
    }

    @Override
    public LlmProvider provider() {
        return provider;
    }

    @Override
    public Optional<String> model() {
        return Optional.ofNullable(chatModel.getOptions()).map(ChatOptions::getModel);
    }

    @Override
    public ChatModel chatModel() {
        return chatModel;
    }

    @Override
    public ChatClient chatClient() {
        return chatClient;
    }

    @Override
    public ChatClient.ChatClientRequestSpec prompt(String system, String user, ChatOptions.Builder<?> options) {
        Objects.requireNonNull(user, "user message must not be null");
        var spec = chatClient.prompt();
        if (StringUtils.isNotBlank(system)) {
            spec = spec.system(system);
        }
        if (options != null) {
            spec = spec.options(options);
        }
        return spec.user(user);
    }

    @Override
    public String toString() {
        return "SpringAiLlmClient[provider=" + provider + ", model=" + model().orElse("unknown") + "]";
    }
}
