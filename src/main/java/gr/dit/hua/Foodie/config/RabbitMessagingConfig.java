package gr.dit.hua.Foodie.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMessagingConfig {

    @Bean
    Queue orderSmsQueue(
            @Value("${app.messaging.order-sms-queue}") String queueName,
            @Value("${app.messaging.order-sms-dlq}") String deadLetterQueueName) {
        return QueueBuilder.durable(queueName)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", deadLetterQueueName)
                .build();
    }

    @Bean
    Queue orderSmsDeadLetterQueue(@Value("${app.messaging.order-sms-dlq}") String queueName) {
        return QueueBuilder.durable(queueName).build();
    }
}