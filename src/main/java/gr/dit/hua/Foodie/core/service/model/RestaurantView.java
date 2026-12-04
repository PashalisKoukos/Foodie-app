package gr.dit.hua.Foodie.core.service.model;

/**
 * Represents a restaurant in API responses.
 */
public record RestaurantView(
        Long id,
        String name,
        String cuisine,
        String region,
        String address,
        boolean isOpen,
        java.math.BigDecimal minimumOrderAmount,
        String ownerUsername
) {
}
