package tungnn.tutor.java.ai.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import reactor.core.publisher.Flux;

public final class LlmTimingAdvisor implements CallAdvisor, StreamAdvisor {
    private static final Logger LOGGER = LoggerFactory.getLogger(LlmTimingAdvisor.class);

    private final String label;

    public LlmTimingAdvisor(String label) {
        this.label = label;
    }

    @Override
    public String getName() {
        return "llmTimingAdvisor";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.TIMING;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        var start = System.nanoTime();
        try {
            return chain.nextCall(request);
        } finally {
            logElapsed("chat", start);
        }
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        return Flux.defer(() -> {
            var start = System.nanoTime();
            return chain.nextStream(request).doFinally(signal -> logElapsed("stream", start));
        });
    }

    private void logElapsed(String operation, long startNanos) {
        LOGGER.debug("LLM {} [{}] took {} ms", operation, label, (System.nanoTime() - startNanos) / 1_000_000);
    }
}
