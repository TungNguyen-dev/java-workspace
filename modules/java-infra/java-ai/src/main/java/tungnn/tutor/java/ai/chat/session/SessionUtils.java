package tungnn.tutor.java.ai.chat.session;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.ChatModelSummarizer;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import tungnn.tutor.java.ai.chat.client.LlmClient;

public final class SessionUtils {
    private SessionUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static SessionService inMemoryService() {
        return service(InMemorySessionRepository.builder().build());
    }

    public static SessionService inMemoryService(Duration timeToLive) {
        return DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build())
                .defaultTimeToLive(timeToLive)
                .build();
    }

    public static SessionService service(SessionRepository repository) {
        return DefaultSessionService.builder().sessionRepository(repository).build();
    }

    public static List<Advisor> advisors(SessionService service) {
        return SessionAdvisors.builder(service).build();
    }

    public static List<Advisor> windowAdvisors(SessionService service, int maxTurns, int keepTurns) {
        // compaction runs synchronously so batch tools get deterministic history
        return SessionAdvisors.builder(service)
                .compaction(
                        new TurnCountTrigger(maxTurns),
                        WindowCompactionStrategy.builder().lastTurns(keepTurns).build())
                .asyncCompaction(false)
                .build();
    }

    public static List<Advisor> summarizingAdvisors(
            SessionService service, ChatModel summarizer, int maxTurns, int keepTurns) {
        return SessionAdvisors.builder(service)
                .compaction(
                        new TurnCountTrigger(maxTurns),
                        WindowCompactionStrategy.builder()
                                .lastTurns(keepTurns)
                                .summarizer(
                                        ChatModelSummarizer.builder(summarizer).build())
                                .build())
                .asyncCompaction(false)
                .build();
    }

    public static SessionChat chat(LlmClient client, SessionService service, String sessionId) {
        return chat(client, service, advisors(service), sessionId);
    }

    public static SessionChat chat(LlmClient client, SessionService service, List<Advisor> advisors, String sessionId) {
        return new SessionChat(client, service, advisors, sessionId);
    }

    public static SessionChat chat(
            LlmClient client,
            SessionService service,
            List<Advisor> advisors,
            String sessionId,
            ChatOptions.Builder<?> options) {
        return new SessionChat(client, service, advisors, sessionId, options);
    }

    public static String newSessionId() {
        return UUID.randomUUID().toString();
    }
}
