package tungnn.tutor.java.spring.cache;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class ProductService {

    private final Map<String, Product> store = new ConcurrentHashMap<>();
    private final AtomicInteger loads = new AtomicInteger();

    @Cacheable("products")
    public Product find(String id) {
        loads.incrementAndGet();
        return store.getOrDefault(id, new Product(id, "unknown"));
    }

    @CachePut(value = "products", key = "#product.id()")
    public Product save(Product product) {
        store.put(product.id(), product);
        return product;
    }

    @CacheEvict("products")
    public void delete(String id) {
        store.remove(id);
    }

    public int loads() {
        return loads.get();
    }
}
