package gr.dit.hua.Foodie.core.service.model;

/**
 * Represents a restaurant menu item in API responses.
 */
public record RestaurantItemView(
        Long id,
        String name,
        String description,
        java.math.BigDecimal price,
        boolean available,
        Long restaurantId
) {
}