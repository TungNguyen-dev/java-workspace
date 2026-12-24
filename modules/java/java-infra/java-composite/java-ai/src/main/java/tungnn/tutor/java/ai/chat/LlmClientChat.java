package tungnn.tutor.java.ai.chat;

import java.util.Objects;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.prompt.ChatOptions;
import tungnn.tutor.java.ai.client.LlmClient;

public final class LlmClientChat implements TextChat {

    private final LlmClient client;
    private final ChatOptions.Builder<?> options;

    public LlmClientChat(LlmClient client) {
        this(client, null);
    }

    public LlmClientChat(LlmClient client, ChatOptions.Builder<?> options) {
        this.client = Objects.requireNonNull(client, "client must not be null");
        this.options = options;
    }

    public String label() {
        return client.provider().cliName() + ":" + client.model().orElse("default");
    }

    public LlmClientChat withAdvisors(Advisor... advisors) {
        return new LlmClientChat(client.withAdvisors(advisors), options);
    }

    @Override
    public String chat(String system, String user) {
        return client.chat(system, user, options);
    }
}
