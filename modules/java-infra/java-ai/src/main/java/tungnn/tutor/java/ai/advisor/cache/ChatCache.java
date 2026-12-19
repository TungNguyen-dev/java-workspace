package tungnn.tutor.java.ai.advisor.cache;

import java.util.Optional;

public interface ChatCache {

    Optional<String> find(String namespace, String key);

    void save(String namespace, String key, String answer);

    void evict(String namespace, String key);
}
