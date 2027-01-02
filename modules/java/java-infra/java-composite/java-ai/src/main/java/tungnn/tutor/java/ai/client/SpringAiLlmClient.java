package tungnn.tutor.java.ai.client;

import java.util.Objects;
import java.util.Optional;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import tungnn.tutor.java.ai.log.LlmCallLogUtils;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.foundation.string.StringUtils;

public final class SpringAiLlmClient implements LlmClient {
    private final LlmProvider provider;
    private final ChatModel chatModel;
    private final ChatClient chatClient;

    public SpringAiLlmClient(ChatModel chatModel, LlmProvider provider) {
        this(provider, LlmCallLogUtils.wrap(requireNonNull(chatModel), provider));
    }

    private SpringAiLlmClient(LlmProvider provider, ChatModel chatModel) {
        this(chatModel, provider, ChatClient.builder(chatModel).build());
    }

    private SpringAiLlmClient(ChatModel chatModel, LlmProvider provider, ChatClient chatClient) {
        this.chatModel = Objects.requireNonNull(chatModel, "chatModel must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.chatClient = chatClient;
    }

    private static ChatModel requireNonNull(ChatModel chatModel) {
        return Objects.requireNonNull(chatModel, "chatModel must not be null");
    }

    @Override
    public LlmClient withAdvisors(Advisor... advisors) {
        return new SpringAiLlmClient(
                chatModel,
                provider,
                chatClient.mutate().defaultAdvisors(advisors).build());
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
