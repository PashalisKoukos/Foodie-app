package gr.dit.hua.Foodie.core.port.dto;

public record CourierDeliveryRequest(
        String idempotencyKey,
        Long orderId,
        String pickupAddress,
        String deliveryAddress,
        String customerPhone,
        String callbackUrl
) {}
