package gr.dit.hua.Foodie.core.port.dto;

public record CourierDeliveryResponse(
        String trackingId,
        Long orderId,
        String status,
        Integer estimatedMinutes
) {}
