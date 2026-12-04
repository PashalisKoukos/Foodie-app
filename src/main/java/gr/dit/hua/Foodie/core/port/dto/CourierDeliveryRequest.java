package gr.dit.hua.Foodie.core.port.dto;

/**
 * Carries the delivery details sent from Foodie to the courier service.
 */
public record CourierDeliveryRequest(
        String idempotencyKey,
        Long orderId,
        String pickupAddress,
        String deliveryAddress,
        String customerPhone,
        String callbackUrl
) {}
