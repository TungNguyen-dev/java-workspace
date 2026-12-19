package tungnn.tutor.java.ai.advisor.usage;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientMessageAggregator;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import reactor.core.publisher.Flux;
import tungnn.tutor.java.ai.advisor.AdvisorOrder;
import tungnn.tutor.java.ai.model.ChatModelFailure;

public final class ChatUsageAdvisor implements CallAdvisor, StreamAdvisor {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatUsageAdvisor.class);

    private final List<ChatUsageListener> listeners;

    public ChatUsageAdvisor(ChatUsageListener... listeners) {
        this.listeners = List.of(listeners);
    }

    @Override
    public String getName() {
        return "chatUsageAdvisor";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.USAGE;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        try {
            var response = chain.nextCall(request);
            reply(ChatUsageUtils.replyOf(response.chatResponse()));
            return response;
        } catch (ChatModelFailure e) {
            failure(e);
            throw e.original();
        } catch (RuntimeException | Error e) {
            failure(null);
            throw e;
        }
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        return Flux.defer(() -> new ChatClientMessageAggregator()
                .aggregateChatClientResponse(
                        chain.nextStream(request), response -> reply(ChatUsageUtils.replyOf(response.chatResponse())))
                .onErrorMap(ChatModelFailure.class, e -> {
                    failure(e);
                    return e.original();
                }));
    }

    private void reply(ChatReply reply) {
        if (reply.truncated()) {
            LOGGER.warn("LLM reply was truncated (finish reason TRUNCATED)");
        }
        listeners.forEach(listener -> listener.onReply(reply));
    }

    private void failure(ChatModelFailure failure) {
        var partial = failure == null || failure.partial() == null ? null : ChatUsageUtils.replyOf(failure.partial());
        // a failure without token data is counted as a plain failure, not as an unreported call as well
        var reported = partial != null && partial.hasTokens() ? partial : null;
        listeners.forEach(listener -> listener.onFailure(reported));
    }
}
