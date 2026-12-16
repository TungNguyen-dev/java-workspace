package tungnn.tutor.java.spring.cache;

import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    @Profile("redis")
    public RedisCacheManagerBuilderCustomizer immediateWrites(RedisConnectionFactory connectionFactory) {
        // Writes are asynchronous by default, so a read right after a put or evict could see stale data.
        return builder ->
                builder.cacheWriter(RedisCacheWriter.create(connectionFactory, writer -> writer.immediateWrites()));
    }
}
