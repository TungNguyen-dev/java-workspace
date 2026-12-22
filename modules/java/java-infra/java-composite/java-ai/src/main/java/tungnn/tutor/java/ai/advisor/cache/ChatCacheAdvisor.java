package tungnn.tutor.java.ai.advisor.cache;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.advisor.AdvisorOrder;
import tungnn.tutor.java.ai.chat.Evictable;
import tungnn.tutor.java.ai.chat.LlmOutputUtils;

public final class ChatCacheAdvisor implements CallAdvisor, Evictable {

    private final ChatCache cache;
    private final CacheMode mode;
    private final String namespace;
    private final String modelKey;
    private final AtomicInteger hits = new AtomicInteger();
    private final AtomicInteger misses = new AtomicInteger();

    public ChatCacheAdvisor(ChatCache cache, CacheMode mode, String namespace, String modelKey) {
        this.cache = Objects.requireNonNull(cache, "cache must not be null");
        this.mode = Objects.requireNonNull(mode, "mode must not be null");
        this.namespace = Objects.requireNonNull(namespace, "namespace must not be null");
        this.modelKey = Objects.requireNonNull(modelKey, "modelKey must not be null");
    }

    @Override
    public String getName() {
        return "chatCacheAdvisor";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.CACHE;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        var key = keyOf(systemOf(request.prompt()), userOf(request.prompt()));
        if (mode.reads()) {
            var cached = cache.find(namespace, key);
            if (cached.isPresent()) {
                hits.incrementAndGet();
                return new ChatClientResponse(answer(cached.get()), request.context());
            }
        }
        if (mode == CacheMode.REFRESH) {
            // dropped first, so a failed refresh cannot bring the replaced answer back
            cache.evict(namespace, key);
        }
        misses.incrementAndGet();
        var response = chain.nextCall(request);
        var text = textOf(response.chatResponse());
        // an answer with nothing left after cleaning is useless to every caller and must be asked again
        if (mode.writes() && text != null && !LlmOutputUtils.clean(text).isBlank()) {
            cache.save(namespace, key, text);
        }
        return response;
    }

    @Override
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

    private static ChatResponse answer(String text) {
        return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(text))))
                .build();
    }

    private static String textOf(ChatResponse response) {
        return response == null
                        || response.getResult() == null
                        || response.getResult().getOutput() == null
                ? null
                : response.getResult().getOutput().getText();
    }

    private static String systemOf(Prompt prompt) {
        return prompt.getInstructions().stream()
                .filter(SystemMessage.class::isInstance)
                .map(message -> message.getText())
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse(null);
    }

    private static String userOf(Prompt prompt) {
        return prompt.getInstructions().stream()
                .filter(UserMessage.class::isInstance)
                .map(message -> message.getText())
                .reduce((left, right) -> right)
                .orElse(null);
    }
}
