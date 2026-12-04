package gr.dit.hua.Foodie.core.service.model;

import gr.dit.hua.Foodie.core.model.OrderStatus;
import gr.dit.hua.Foodie.core.model.OrderType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Read-only representation of an order returned by the Foodie REST API.
 * Courier fields remain empty until a delivery order is marked READY and the
 * courier delivery has been created.
 */
@Schema(description = "Order details, including courier tracking information when available.")
public record OrderView(
        Long id,
        String customerUsername,
        String restaurantName,
        List<OrderItemView> items,
        BigDecimal totalPrice,
        OrderStatus status,
        String deliveryAddress,
        OrderType orderType,
        Instant createdAt,
        @Schema(description = "Courier tracking ID; null until a courier delivery is created.", example = "TRK-12AB34CD56EF")
        String courierTrackingId,
        @Schema(description = "Latest status reported by the courier.", example = "PENDING")
        String courierStatus,
        @Schema(description = "Latest estimated delivery time in minutes; null before courier dispatch.", example = "35")
        Integer courierEstimatedMinutes
) {}
