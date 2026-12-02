package gr.dit.hua.Foodie.web.ui;

import gr.dit.hua.Foodie.core.service.RestaurantService;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * - Home route: GET / -> view "home"
 * - Optional query filters: "region", "cuisine" (trimmed, blank values ignored)
 * - Filter behavior: both -> region match + case-insensitive cuisine filter; single -> matching service lookup; none -> all restaurants
 * - Model attributes: "restaurants", "selectedRegion", "selectedCuisine"
 */
@Controller
public class HomeController {

    private final RestaurantService restaurantService;

    // Injects the restaurant service used to query available restaurants.
    public HomeController(final RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    // Renders the home page with optional filtering by region, cuisine, or both.
    @GetMapping("/")
    public String home(@RequestParam(required = false) String region, @RequestParam(required = false) String cuisine, Model model) {
        boolean hasRegion = region != null && !region.isBlank();
        boolean hasCuisine = cuisine != null && !cuisine.isBlank();

        List<RestaurantView> restaurants;
        if (hasRegion && hasCuisine) {
            restaurants = restaurantService.getRestaurantsByRegion(region.trim()).stream()
                    .filter(r -> r.cuisine().equalsIgnoreCase(cuisine.trim()))
                    .toList();
        } else if (hasRegion) {
            restaurants = restaurantService.getRestaurantsByRegion(region.trim());
        } else if (hasCuisine) {
            restaurants = restaurantService.getRestaurantsByCuisine(cuisine.trim());
        } else {
            restaurants = restaurantService.getAllRestaurants();
        }

        model.addAttribute("restaurants", restaurants);
        model.addAttribute("selectedRegion", region);
        model.addAttribute("selectedCuisine", cuisine);
        return "home";
    }
}