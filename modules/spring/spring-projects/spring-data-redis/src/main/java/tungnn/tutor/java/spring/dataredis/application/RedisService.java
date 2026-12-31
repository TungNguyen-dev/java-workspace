package tungnn.tutor.java.spring.dataredis.application;

import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tungnn.tutor.java.spring.dataredis.domain.Session;
import tungnn.tutor.java.spring.dataredis.domain.SessionRepository;

@Service
public class RedisService {

    public static final String CHANNEL = "news";

    private final StringRedisTemplate redis;
    private final SessionRepository sessions;
    private final List<String> receivedMessages;

    public RedisService(StringRedisTemplate redis, SessionRepository sessions, List<String> receivedMessages) {
        this.redis = redis;
        this.sessions = sessions;
        this.receivedMessages = receivedMessages;
    }

    public Long increment(String name) {
        return redis.opsForValue().increment("counter:" + name);
    }

    public Session login(String user) {
        return sessions.save(new Session(UUID.randomUUID().toString(), user));
    }

    public List<Session> sessionsOf(String user) {
        return sessions.findByUser(user);
    }

    public void publish(String message) {
        redis.convertAndSend(CHANNEL, message);
    }

    public List<String> messages() {
        return receivedMessages;
    }
}
