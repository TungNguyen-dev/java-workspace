package tungnn.tutor.java.spring.websocket;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Type;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatTest {

    @LocalServerPort
    int port;

    @Test
    void broadcastsChatMessageToSubscribers() throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
        StompSession session = client.connectAsync(
                        "ws://localhost:" + port + "/ws/websocket", new StompSessionHandlerAdapter() {})
                .get(5, TimeUnit.SECONDS);
        var received = new CompletableFuture<ChatMessage>();
        session.subscribe("/topic/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessage.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.complete((ChatMessage) payload);
            }
        });

        // The simple broker registers subscriptions asynchronously, so resend until the first echo arrives.
        for (int i = 0; i < 50 && !received.isDone(); i++) {
            session.send("/app/chat", new ChatMessage("ann", "hi"));
            Thread.sleep(100);
        }

        assertThat(received.get(1, TimeUnit.SECONDS)).isEqualTo(new ChatMessage("ann", "hi"));
        session.disconnect();
        client.stop();
    }
}
