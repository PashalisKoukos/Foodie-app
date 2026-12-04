package gr.dit.hua.Foodie.web.rest.model;

import gr.dit.hua.Foodie.core.model.OrderStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Contains the requested next status for an order.
 */
public record UpdateOrderStatusRequest(
        @NotNull(message = "Order status is required")
        OrderStatus status
) {
}