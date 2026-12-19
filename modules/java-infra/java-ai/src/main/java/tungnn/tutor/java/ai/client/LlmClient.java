package tungnn.tutor.java.ai.client;

import java.util.Objects;
import java.util.Optional;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import reactor.core.publisher.Flux;
import tungnn.tutor.java.ai.provider.LlmProvider;

public interface LlmClient {
    LlmProvider provider();

    Optional<String> model();

    ChatModel chatModel();

    ChatClient chatClient();

    LlmClient withAdvisors(Advisor... advisors);

    ChatClient.ChatClientRequestSpec prompt(String system, String user, ChatOptions.Builder<?> options);

    default ChatClient.ChatClientRequestSpec prompt(String system, String user) {
        return prompt(system, user, null);
    }

    default String chat(String user) {
        return chat(null, user);
    }

    default String chat(String system, String user) {
        return chat(system, user, null);
    }

    default String chat(String system, String user, ChatOptions.Builder<?> options) {
        return prompt(system, user, options).call().content();
    }

    default ChatResponse chatResponse(String system, String user) {
        return chatResponse(system, user, null);
    }

    default ChatResponse chatResponse(String system, String user, ChatOptions.Builder<?> options) {
        return prompt(system, user, options).call().chatResponse();
    }

    default <T> T entity(String system, String user, Class<T> type) {
        return prompt(system, user).call().entity(type);
    }

    default Flux<String> stream(String system, String user) {
        return stream(system, user, null);
    }

    default Flux<String> stream(String system, String user, ChatOptions.Builder<?> options) {
        Objects.requireNonNull(user, "user message must not be null");
        return Flux.defer(() -> prompt(system, user, options).stream().content());
    }
}
