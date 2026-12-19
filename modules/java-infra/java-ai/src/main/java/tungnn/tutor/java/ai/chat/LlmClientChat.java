package tungnn.tutor.java.ai.chat;

import tungnn.tutor.java.ai.chat.model.ChatReply;
import tungnn.tutor.java.ai.chat.model.ChatUsageUtils;
import java.util.Objects;
import org.springframework.ai.chat.prompt.ChatOptions;
import tungnn.tutor.java.ai.chat.client.LlmClient;

public final class LlmClientChat implements TextChat, MeteredChat {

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

    @Override
    public String chat(String system, String user) {
        return chatWithUsage(system, user).text();
    }

    @Override
    public ChatReply chatWithUsage(String system, String user) {
        return ChatUsageUtils.replyOf(client.chatResponse(system, user, options));
    }
}
