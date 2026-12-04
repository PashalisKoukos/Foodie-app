package gr.dit.hua.Foodie.core.service;

import gr.dit.hua.Foodie.core.service.model.RestaurantItemView;

import java.math.BigDecimal;
import java.util.List;

/**
 * Defines business operations for restaurant menu items.
 */
public interface RestaurantItemService {
    /** Returns all menu items belonging to a restaurant. */
    List<RestaurantItemView> getItemsByRestaurantId(Long restaurantId);

    /** Adds a menu item to a restaurant. */
    void addItem(Long restaurantId, String ownerUsername, String name, String description, BigDecimal price, boolean available);

    /** Changes the price of an item after checking restaurant ownership. */
    void updatePrice(Long itemId, String ownerUsername, BigDecimal price);

    /** Deletes an item after checking restaurant ownership. */
    void deleteItem(Long itemId, String ownerUsername);

    /** Changes whether an item is available for ordering. */
    void setAvailability(Long itemId, String ownerUsername, boolean available);
}
