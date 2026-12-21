package tungnn.tutor.java.tool.llm;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.session.SessionService;
import tungnn.tutor.java.ai.advisor.usage.ChatReply;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageUtils;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.chat.session.SessionUtils;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmSettings;

public final class LlmChatService {

    private static final Duration CONVERSATION_TTL = Duration.ofHours(1);
    private static final int MAX_TURNS = 20;
    private static final int KEEP_TURNS = 10;

    private final BiFunction<LlmSettings, UnaryOperator<String>, LlmClient> clientFactory;
    private final Map<String, LlmClient> clients = new ConcurrentHashMap<>();
    private final SessionService sessions = SessionUtils.inMemoryService(CONVERSATION_TTL);
    private final List<Advisor> advisors = SessionUtils.windowAdvisors(sessions, MAX_TURNS, KEEP_TURNS);

    public LlmChatService() {
        this(LlmClientUtils::create);
    }

    public LlmChatService(BiFunction<LlmSettings, UnaryOperator<String>, LlmClient> clientFactory) {
        this.clientFactory = clientFactory;
    }

    public LlmChat open(LlmChoice choice, LlmEnv env) {
        var settings = choice.toSettings();
        var lookup = env.lookup();
        var client = clients.computeIfAbsent(
                LlmChatUtils.specKey(settings, lookup), key -> clientFactory.apply(settings, lookup));
        return (system, message, conversation, reset) -> {
            if (conversation == null) {
                return toReply(ChatUsageUtils.replyOf(client.chatResponse(system, message)));
            }
            var chat = SessionUtils.chat(client, sessions, advisors, conversation);
            if (reset) {
                chat.clear();
            }
            return toReply(ChatUsageUtils.replyOf(chat.chatResponse(system, message)));
        };
    }

    private static LlmReply toReply(ChatReply reply) {
        return new LlmReply(reply.text(), reply.inputTokens(), reply.outputTokens(), reply.costUsd());
    }
}
