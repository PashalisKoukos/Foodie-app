package gr.dit.hua.Foodie.core.port.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Courier delivery details returned by Foodie's delivery tracking endpoint.
 *
 * @param trackingId public tracking identifier assigned by the courier
 * @param orderId Foodie order identifier associated with the delivery
 * @param status latest delivery status reported by the courier
 * @param estimatedMinutes current estimated time to delivery, in minutes
 */
@Schema(description = "Courier tracking and ETA details for a Foodie delivery order.")
public record CourierDeliveryResponse(
        @Schema(description = "Public tracking identifier assigned by the courier.", example = "TRK-12AB34CD56EF")
        String trackingId,
        @Schema(description = "Foodie order ID associated with this delivery.", example = "1")
        Long orderId,
        @Schema(description = "Current courier delivery status.", example = "PENDING")
        String status,
        @Schema(description = "Estimated time to delivery, in minutes.", example = "35")
        Integer estimatedMinutes
) {}
