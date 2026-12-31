package tungnn.tutor.java.spring.dataredis.infrastructure;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import tungnn.tutor.java.spring.dataredis.application.RedisService;

@Configuration
public class PubSubConfig {

    @Bean
    public List<String> receivedMessages() {
        return new CopyOnWriteArrayList<>();
    }

    @Bean
    public RedisMessageListenerContainer listenerContainer(
            RedisConnectionFactory connectionFactory, List<String> receivedMessages) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(
                (message, pattern) -> receivedMessages.add(new String(message.getBody(), StandardCharsets.UTF_8)),
                new ChannelTopic(RedisService.CHANNEL));
        return container;
    }
}
