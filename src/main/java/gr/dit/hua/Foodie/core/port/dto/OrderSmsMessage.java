package gr.dit.hua.Foodie.core.port.dto;

/**
 * Message sent to the NOC service for an order confirmation SMS.
 *
 * @param orderId identifier of the persisted order
 * @param correlationId identifier used to trace the message across services
 * @param e164 destination phone number
 * @param content SMS text
 */
public record OrderSmsMessage(
        Long orderId,
        String correlationId,
        String e164,
        String content
) {
}