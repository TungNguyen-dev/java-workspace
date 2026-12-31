package tungnn.tutor.java.spring.dataredis.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.index.Indexed;

@RedisHash(value = "session", timeToLive = 3600)
public record Session(@Id String id, @Indexed String user) {}
