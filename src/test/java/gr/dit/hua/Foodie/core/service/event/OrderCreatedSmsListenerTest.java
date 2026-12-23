package gr.dit.hua.Foodie.core.service.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import gr.dit.hua.Foodie.core.port.dto.OrderSmsMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Verifies the producer's message contract and failure handling. The broker
 * is mocked here, so ACK and redelivery are verified separately with RabbitMQ.
 */
@ExtendWith(MockitoExtension.class)
class OrderCreatedSmsListenerTest {
    @Mock private RabbitTemplate rabbit;
    private final ObjectMapper json = new ObjectMapper();
    private OrderCreatedSmsListener listener;

    @BeforeEach
    void setUp() {
        MDC.clear();
        listener = new OrderCreatedSmsListener(rabbit, json, "order-sms");
    }

    @AfterEach
    void clearContext() {
        MDC.clear();
    }

    private OrderCreatedEvent order(String phone) {
        return new OrderCreatedEvent(12L, phone, "Test Bakery", new BigDecimal("10.00"));
    }

    /**
     * The message body and AMQP properties must share the incoming request
     * identifier so that Foodie and the consumer can correlate their logs.
     */
    @Test
    void publishesOrderAndCorrelationId() throws Exception {
        MDC.put("requestId", "request-12");
        listener.sendConfirmation(order("+306900000001"));
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<MessagePostProcessor> processor = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbit).convertAndSend(eq(""), eq("order-sms"), body.capture(), processor.capture());
        OrderSmsMessage message = json.readValue(body.getValue(), OrderSmsMessage.class);
        assertEquals(12L, message.orderId());
        assertEquals("request-12", message.correlationId());
        assertEquals("+306900000001", message.e164());
        assertTrue(message.content().contains("Test Bakery"));
        Message amqp = new Message(new byte[0]);
        assertEquals("request-12", processor.getValue().postProcessMessage(amqp)
                .getMessageProperties().getCorrelationId());
    }

    /**
     * Background work may have no request context. The producer must then
     * generate a usable correlation ID and propagate it consistently.
     */
    @Test
    void missingRequestIdGeneratesCorrelationId() throws Exception {
        listener.sendConfirmation(order("+306900000001"));
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(rabbit).convertAndSend(eq(""), eq("order-sms"), body.capture(), any(MessagePostProcessor.class));
        String correlationId = json.readValue(body.getValue(), OrderSmsMessage.class).correlationId();
        assertNotNull(correlationId);
        assertFalse(correlationId.isBlank());
    }

    /**
     * An order without a phone number cannot receive an SMS. Skipping the
     * publication prevents an invalid message from reaching the consumer.
     */
    @Test
    void missingPhoneSkipsPublication() {
        listener.sendConfirmation(order(" "));
        verifyNoInteractions(rabbit);
    }

    /**
     * A broker error happens after the order transaction has committed.
     * The listener logs the failure and returns without undoing that order.
     */
    @Test
    void brokerFailureDoesNotEscapeListener() {
        doThrow(new AmqpException("Broker unavailable"))
                .when(rabbit).convertAndSend(anyString(), anyString(), anyString(), any(MessagePostProcessor.class));
        assertDoesNotThrow(() -> listener.sendConfirmation(order("+306900000001")));
        verify(rabbit).convertAndSend(eq(""), eq("order-sms"), anyString(), any(MessagePostProcessor.class));
    }
}
