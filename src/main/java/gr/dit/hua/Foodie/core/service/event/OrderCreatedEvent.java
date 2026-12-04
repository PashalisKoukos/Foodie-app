package gr.dit.hua.Foodie.core.service.event;

import java.math.BigDecimal;

/**
 * Carries the order details required to send a customer confirmation after
 * the order transaction commits.
 *
 * @param orderId ID of the persisted order
 * @param customerPhone customer's phone number in E.164 format
 * @param restaurantName name of the restaurant that received the order
 * @param totalPrice total amount charged for the order
 */
public record OrderCreatedEvent(
        Long orderId,
        String customerPhone,
        String restaurantName,
        BigDecimal totalPrice
) {
}
