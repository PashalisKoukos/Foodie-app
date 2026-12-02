package gr.dit.hua.Foodie.web.ui;

import gr.dit.hua.Foodie.core.service.RestaurantService;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * - Route base path: /owner
 * - Dashboard route: /owner/owner_page -> view "owner/owner_page"
 * - Toggle open/closed route: POST /owner/toggle-status -> redirect "/owner/owner_page"
 * - Default closed state when unauthenticated or restaurant not found: false
*/
@Controller
@RequestMapping("/owner")
public class OwnerController {

    private final RestaurantService restaurantService;

    // Injects the restaurant service required to fetch and update store state.
    public OwnerController(final RestaurantService restaurantService) {
        if (restaurantService == null) throw new NullPointerException();
        this.restaurantService = restaurantService;
    }

    // Loads the owner's dashboard page along with their restaurant details and open/closed status.
    @GetMapping("/owner_page")
    public String dashboard(final Model model, final Authentication authentication) {
        boolean isOpen = false;
        if (authentication != null && authentication.getName() != null) {
            final RestaurantView restaurant = restaurantService.getRestaurantByOwnerUsername(authentication.getName());
            model.addAttribute("restaurant", restaurant);
            if (restaurant != null) isOpen = restaurant.isOpen();
        }
        model.addAttribute("isOpen", isOpen);
        return "owner/owner_page";
    }

    // Toggles the restaurant's open/closed status for the currently authenticated owner and reloads the dashboard.
    @PostMapping("/toggle-status")
    public String toggleStatus(final Authentication authentication) {
        if (authentication != null && authentication.getName() != null) restaurantService.toggleOpenStatusByOwnerUsername(authentication.getName());
        return "redirect:/owner/owner_page";
    }
}