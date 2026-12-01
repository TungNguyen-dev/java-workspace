package tungnn.tutor.java.ai.chat.cache;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.util.LlmOutputUtils;

public final class CachingTextChat implements TextChat {

    private final TextChat delegate;
    private final ChatCache cache;
    private final CacheMode mode;
    private final String namespace;
    private final String modelKey;
    private final AtomicInteger hits = new AtomicInteger();
    private final AtomicInteger misses = new AtomicInteger();

    public CachingTextChat(TextChat delegate, ChatCache cache, CacheMode mode, String namespace, String modelKey) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.cache = Objects.requireNonNull(cache, "cache must not be null");
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        this.namespace = Objects.requireNonNull(namespace, "namespace must not be null");
        this.modelKey = Objects.requireNonNull(modelKey, "modelKey must not be null");
    }

    @Override
    public String chat(String system, String user) {
        var key = keyOf(system, user);
        if (mode.reads()) {
            var cached = cache.find(namespace, key);
            if (cached.isPresent()) {
                hits.incrementAndGet();
                return cached.get();
            }
        }
        if (mode == CacheMode.REFRESH) {
            // dropped first, so a failed refresh cannot bring the replaced answer back
            cache.evict(namespace, key);
        }
        misses.incrementAndGet();
        var answer = delegate.chat(system, user);
        // an answer with nothing left after cleaning is useless to every caller and must be asked again
        if (mode.writes() && !LlmOutputUtils.clean(answer).isBlank()) {
            cache.save(namespace, key, answer);
        }
        return answer;
    }

    public void evict(String system, String user) {
        cache.evict(namespace, keyOf(system, user));
    }

    public int hits() {
        return hits.get();
    }

    public int misses() {
        return misses.get();
    }

    private String keyOf(String system, String user) {
        return CacheKeyUtils.sha256(namespace, modelKey, system, user);
    }
}
