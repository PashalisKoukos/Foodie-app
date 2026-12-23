package gr.dit.hua.Foodie.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the durable queues used for order confirmation SMS messages.
 */
@Configuration
public class RabbitMessagingConfig {

    /**
     * Configures the main queue to route rejected messages to the dead-letter queue.
     *
     * @param queueName name of the main SMS queue
     * @param deadLetterQueueName routing key matching the dead-letter queue name
     * @return the durable SMS queue
     */
    @Bean
    Queue orderSmsQueue(
            @Value("${app.messaging.order-sms-queue}") String queueName,
            @Value("${app.messaging.order-sms-dlq}") String deadLetterQueueName) {
        // The default exchange routes using the destination queue name.
        return QueueBuilder.durable(queueName)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", deadLetterQueueName)
                .build();
    }

    /**
     * Declares the destination for SMS messages that cannot be processed.
     *
     * @param queueName name of the dead-letter queue
     * @return the durable dead-letter queue
     */
    @Bean
    Queue orderSmsDeadLetterQueue(@Value("${app.messaging.order-sms-dlq}") String queueName) {
        return QueueBuilder.durable(queueName).build();
    }
}
