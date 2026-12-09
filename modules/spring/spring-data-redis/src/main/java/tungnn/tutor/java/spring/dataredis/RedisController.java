package tungnn.tutor.java.spring.dataredis;

import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RedisController {

    private final StringRedisTemplate redis;
    private final SessionRepository sessions;
    private final List<String> receivedMessages;

    public RedisController(StringRedisTemplate redis, SessionRepository sessions, List<String> receivedMessages) {
        this.redis = redis;
        this.sessions = sessions;
        this.receivedMessages = receivedMessages;
    }

    @PostMapping("/counters/{name}")
    public Long increment(@PathVariable String name) {
        return redis.opsForValue().increment("counter:" + name);
    }

    @PostMapping("/sessions/{user}")
    public Session login(@PathVariable String user) {
        return sessions.save(new Session(UUID.randomUUID().toString(), user));
    }

    @GetMapping("/sessions/{user}")
    public List<Session> sessionsOf(@PathVariable String user) {
        return sessions.findByUser(user);
    }

    @PostMapping("/messages")
    public void publish(@RequestBody String message) {
        redis.convertAndSend(PubSubConfig.CHANNEL, message);
    }

    @GetMapping("/messages")
    public List<String> messages() {
        return receivedMessages;
    }
}
