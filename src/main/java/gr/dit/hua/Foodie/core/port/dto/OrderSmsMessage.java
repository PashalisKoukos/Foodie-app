package gr.dit.hua.Foodie.core.port.dto;

public record OrderSmsMessage(
        Long orderId,
        String correlationId,
        String e164,
        String content
) {
}