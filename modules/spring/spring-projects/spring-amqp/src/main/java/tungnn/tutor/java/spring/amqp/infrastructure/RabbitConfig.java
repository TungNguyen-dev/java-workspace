package tungnn.tutor.java.spring.amqp.infrastructure;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tungnn.tutor.java.spring.amqp.application.MessageService;

@Configuration
public class RabbitConfig {

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public DirectExchange taskExchange() {
        return new DirectExchange(MessageService.TASK_EXCHANGE);
    }

    @Bean
    public Queue taskQueue() {
        return QueueBuilder.durable(MessageService.TASK_QUEUE)
                .deadLetterExchange(MessageService.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(MessageService.DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Binding taskBinding() {
        return BindingBuilder.bind(taskQueue()).to(taskExchange()).with("task");
    }

    @Bean
    public TopicExchange eventExchange() {
        return new TopicExchange(MessageService.EVENT_EXCHANGE);
    }

    @Bean
    public Queue userEventQueue() {
        return QueueBuilder.durable(MessageService.EVENT_QUEUE).build();
    }

    @Bean
    public Binding userEventBinding() {
        return BindingBuilder.bind(userEventQueue()).to(eventExchange()).with("user.*");
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(MessageService.DEAD_LETTER_EXCHANGE);
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(MessageService.DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(MessageService.DEAD_LETTER_QUEUE);
    }
}
