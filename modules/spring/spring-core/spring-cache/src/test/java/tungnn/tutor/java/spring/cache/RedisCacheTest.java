package tungnn.tutor.java.spring.cache;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("redis")
@Testcontainers
class RedisCacheTest {

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Autowired
    ProductService products;

    @Autowired
    CacheManager cacheManager;

    @Test
    void cachesInRedis() {
        assertThat(cacheManager).isInstanceOf(RedisCacheManager.class);

        products.find("1");
        products.find("1");

        assertThat(products.loads()).isEqualTo(1);
    }
}
