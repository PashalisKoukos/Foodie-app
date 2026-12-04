package gr.dit.hua.Foodie.core.service;

import gr.dit.hua.Foodie.core.service.model.RestaurantView;
import java.util.List;
import java.util.Optional;

/**
 * Defines business operations for restaurant data.
 */
public interface RestaurantService {
    /** Returns all restaurants. */
    List<RestaurantView> getAllRestaurants();

    /** Returns restaurants in the specified region. */
    List<RestaurantView> getRestaurantsByRegion(String region);

    /** Returns restaurants serving the specified cuisine. */
    List<RestaurantView> getRestaurantsByCuisine(String cuisine);

    /** Finds the restaurant managed by the specified owner ID. */
    Optional<RestaurantView> getRestaurantByOwnerId(Long ownerId);

    /** Finds a restaurant by its ID. */
    Optional<RestaurantView> getRestaurantById(Long restaurantId);

    /** Returns the restaurant managed by the specified username. */
    RestaurantView getRestaurantByOwnerUsername(String name);

    /** Toggles the restaurant's open status for the specified owner. */
    void toggleOpenStatusByOwnerUsername(String ownerUsername);
}
