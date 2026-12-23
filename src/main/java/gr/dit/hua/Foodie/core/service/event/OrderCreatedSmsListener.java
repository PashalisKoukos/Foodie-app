package gr.dit.hua.Foodie.core.service.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import gr.dit.hua.Foodie.core.port.dto.OrderSmsMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Publishes an order confirmation message after the order transaction commits.
 * The NOC service handles the actual SMS delivery.
 */
@Component
public class OrderCreatedSmsListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrderCreatedSmsListener.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final String queueName;

    public OrderCreatedSmsListener(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            @Value("${app.messaging.order-sms-queue}") String queueName) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.queueName = queueName;
    }

    /**
     * Builds and publishes the SMS message for a committed order.
     * Publishing failures are logged and do not roll back the committed order.
     *
     * @param event details of the newly created order
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendConfirmation(OrderCreatedEvent event) {
        if (event.customerPhone() == null || event.customerPhone().isBlank()) {
            LOGGER.warn("Order SMS skipped because order {} has no customer phone number.",
                    event.orderId());
            return;
        }

        // Background or non-HTTP requests may not have a request ID in the MDC.
        String requestId = MDC.get("requestId");
        final String correlationId =
                requestId == null || requestId.isBlank()
                        ? UUID.randomUUID().toString()
                        : requestId;

        String amount = NumberFormat
                .getCurrencyInstance(Locale.forLanguageTag("el-GR"))
                .format(event.totalPrice());

        String content = "Thank you for your order from "
                + event.restaurantName()
                + ". The charge is: "
                + amount
                + ".";

        OrderSmsMessage message = new OrderSmsMessage(
                event.orderId(),
                correlationId,
                event.customerPhone(),
                content
        );

        try {
            String json = objectMapper.writeValueAsString(message);

            // Set the AMQP correlation ID as well as including it in the JSON body.
            rabbitTemplate.convertAndSend(
                    "",
                    queueName,
                    json,
                    rabbitMessage -> {
                        rabbitMessage.getMessageProperties()
                                .setCorrelationId(correlationId);
                        return rabbitMessage;
                    }
            );

            LOGGER.info("order_sms_queued orderId={} correlationId={}", event.orderId(), correlationId);
        } catch (JsonProcessingException | org.springframework.amqp.AmqpException exception) {
            LOGGER.error("Order SMS could not be queued orderId={} correlationId={}", event.orderId(), correlationId, exception);
        }
    }
}
