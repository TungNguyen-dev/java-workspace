package tungnn.tutor.java.ai.chat.session;

import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import reactor.core.publisher.Flux;
import tungnn.tutor.java.ai.chat.model.ChatReply;
import tungnn.tutor.java.ai.chat.model.ChatUsageUtils;
import tungnn.tutor.java.ai.chat.MeteredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.core.lib.string.StringUtils;

public final class SessionChat implements TextChat, MeteredChat {

    private final LlmClient client;
    private final SessionService service;
    private final List<Advisor> advisors;
    private final String sessionId;
    private final ChatOptions.Builder<?> options;

    public SessionChat(LlmClient client, SessionService service, List<Advisor> advisors, String sessionId) {
        this(client, service, advisors, sessionId, null);
    }

    public SessionChat(
            LlmClient client,
            SessionService service,
            List<Advisor> advisors,
            String sessionId,
            ChatOptions.Builder<?> options) {
        this.client = Objects.requireNonNull(client, "client must not be null");
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.advisors = List.copyOf(Objects.requireNonNull(advisors, "advisors must not be null"));
        if (StringUtils.isBlank(sessionId)) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
        this.sessionId = sessionId;
        this.options = options;
    }

    public String sessionId() {
        return sessionId;
    }

    public List<Message> history() {
        return service.getActiveMessages(sessionId);
    }

    public void clear() {
        service.delete(sessionId);
    }

    public String chat(String user) {
        return chat(null, user);
    }

    @Override
    public String chat(String system, String user) {
        return chatWithUsage(system, user).text();
    }

    @Override
    public ChatReply chatWithUsage(String system, String user) {
        return ChatUsageUtils.replyOf(spec(system, user).call().chatResponse());
    }

    public Flux<String> stream(String system, String user) {
        return spec(system, user).stream().content();
    }

    private ChatClient.ChatClientRequestSpec spec(String system, String user) {
        return client.prompt(system, user, options).advisors(advisors).advisors(SessionAdvisors.session(sessionId));
    }
}
