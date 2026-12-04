package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.service.RestaurantItemService;
import gr.dit.hua.Foodie.core.service.model.RestaurantItemView;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * - Base path: /api/v1/restaurants/{restaurantId}/items (produces JSON)
 * - Allowed roles: CUSTOMER, OWNER, INTEGRATION_READ, INTEGRATION_WRITE
 * - Endpoint: GET all menu items for the specified restaurantId
 */
@RestController
@RequestMapping(
        value = "/api/v1/restaurants/{restaurantId}/items",
        produces = MediaType.APPLICATION_JSON_VALUE
)
@PreAuthorize("""
        hasAnyRole('CUSTOMER', 'OWNER', 'INTEGRATION_READ', 'INTEGRATION_WRITE')
        """)
public class RestaurantItemResource {

    private final RestaurantItemService restaurantItemService;

    // Injects the restaurant item service and fails fast if null.
    public RestaurantItemResource(final RestaurantItemService restaurantItemService) {
        if (restaurantItemService == null) throw new NullPointerException();
        this.restaurantItemService = restaurantItemService;
    }

    /** Returns all menu items belonging to the specified restaurant. */
    @GetMapping
    public List<RestaurantItemView> getItems(@PathVariable final Long restaurantId) {return restaurantItemService.getItemsByRestaurantId(restaurantId);}
}
