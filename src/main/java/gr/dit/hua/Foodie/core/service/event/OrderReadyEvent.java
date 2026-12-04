package gr.dit.hua.Foodie.core.service.event;

public record OrderReadyEvent(
        Long orderId,
        String pickupAddress,
        String deliveryAddress,
        String customerPhone
) {}
