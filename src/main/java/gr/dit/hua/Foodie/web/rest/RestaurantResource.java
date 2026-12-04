package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.service.RestaurantService;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * - Base path: /api/v1/restaurants (produces JSON)
 * - Allowed roles: CUSTOMER, OWNER, INTEGRATION_READ, INTEGRATION_WRITE
 * - Endpoints: GET all, GET /region/{region}, GET /cuisine/{cuisine}, GET /{restaurantId} (HTTP 200 or 404)
 */
@RestController
@RequestMapping(
        value = "/api/v1/restaurants",
        produces = MediaType.APPLICATION_JSON_VALUE
)
@PreAuthorize("""
        hasAnyRole('CUSTOMER', 'OWNER', 'INTEGRATION_READ', 'INTEGRATION_WRITE')
        """)
public class RestaurantResource {

    private final RestaurantService restaurantService;

    // Injects the restaurant service and fails fast if null.
    public RestaurantResource(final RestaurantService restaurantService) {
        if (restaurantService == null) {
            throw new NullPointerException();
        }
        this.restaurantService = restaurantService;
    }

    /** Returns all restaurants available in the system. */
    @GetMapping
    public List<RestaurantView> restaurants() {return restaurantService.getAllRestaurants();}

    /** Returns restaurants matching the specified region. */
    @GetMapping("/region/{region}")
    public List<RestaurantView> restaurantsByRegion(@PathVariable final String region) {return restaurantService.getRestaurantsByRegion(region);}

    /** Returns restaurants serving the specified cuisine. */
    @GetMapping("/cuisine/{cuisine}")
    public List<RestaurantView> restaurantsByCuisine(@PathVariable final String cuisine) {return restaurantService.getRestaurantsByCuisine(cuisine);}

    /** Returns one restaurant by ID, or HTTP 404 when it does not exist. */
    @GetMapping("/{restaurantId}")
    public ResponseEntity<RestaurantView> restaurantById(@PathVariable final Long restaurantId) {
        return restaurantService.getRestaurantById(restaurantId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
