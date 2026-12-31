package tungnn.tutor.java.spring.dataredis.interfaces;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.dataredis.application.RedisService;
import tungnn.tutor.java.spring.dataredis.domain.Session;

@RestController
public class RedisController {

    private final RedisService redisService;

    public RedisController(RedisService redisService) {
        this.redisService = redisService;
    }

    @PostMapping("/counters/{name}")
    public Long increment(@PathVariable String name) {
        return redisService.increment(name);
    }

    @PostMapping("/sessions/{user}")
    public Session login(@PathVariable String user) {
        return redisService.login(user);
    }

    @GetMapping("/sessions/{user}")
    public List<Session> sessionsOf(@PathVariable String user) {
        return redisService.sessionsOf(user);
    }

    @PostMapping("/messages")
    public void publish(@RequestBody String message) {
        redisService.publish(message);
    }

    @GetMapping("/messages")
    public List<String> messages() {
        return redisService.messages();
    }
}
