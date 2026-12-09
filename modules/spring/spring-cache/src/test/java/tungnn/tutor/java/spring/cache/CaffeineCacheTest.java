package tungnn.tutor.java.spring.cache;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;

@SpringBootTest
class CaffeineCacheTest {

    @Autowired
    ProductService products;

    @Autowired
    CacheManager cacheManager;

    @Test
    void cachesUpdatesAndEvicts() {
        assertThat(cacheManager).isInstanceOf(CaffeineCacheManager.class);

        products.find("1");
        products.find("1");
        assertThat(products.loads()).isEqualTo(1);

        products.save(new Product("1", "Pen"));
        assertThat(products.find("1").name()).isEqualTo("Pen");
        assertThat(products.loads()).isEqualTo(1);

        products.delete("1");
        assertThat(products.find("1").name()).isEqualTo("unknown");
        assertThat(products.loads()).isEqualTo(2);
    }
}
