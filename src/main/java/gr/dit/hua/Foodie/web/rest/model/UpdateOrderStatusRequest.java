package gr.dit.hua.Foodie.web.rest.model;

import gr.dit.hua.Foodie.core.model.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(
        @NotNull(message = "Order status is required")
        OrderStatus status
) {
}