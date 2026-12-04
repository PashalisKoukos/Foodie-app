package gr.dit.hua.Foodie.web.rest.model;

import gr.dit.hua.Foodie.core.model.OrderType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * Contains the customer, restaurant, items, and delivery details for a new order.
 */
public record CreateOrderRequest(

        @NotNull(message = "Customer ID is required")
        @Positive(message = "Customer ID must be positive")
        Long customerId,

        @NotNull(message = "Restaurant ID is required")
        @Positive(message = "Restaurant ID must be positive")
        Long restaurantId,

        @NotEmpty(message = "At least one item is required")
        List<@NotNull @Positive Long> itemIds,

        @NotNull(message = "Order type is required")
        OrderType orderType,

        String deliveryAddress
) {}