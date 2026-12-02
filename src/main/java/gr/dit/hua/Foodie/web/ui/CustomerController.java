package gr.dit.hua.Foodie.web.ui;

import gr.dit.hua.Foodie.core.model.OrderType;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.core.service.RestaurantItemService;
import gr.dit.hua.Foodie.core.service.RestaurantService;
import gr.dit.hua.Foodie.core.service.UserService;
import gr.dit.hua.Foodie.core.service.model.OrderView;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/customer")
public class CustomerController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CustomerController.class);

    private final RestaurantService restaurantService;
    private final RestaurantItemService restaurantItemService;
    private final OrderService orderService;
    private final UserService userService;

    public CustomerController(RestaurantService restaurantService, RestaurantItemService restaurantItemService, OrderService orderService, UserService userService) {
        this.restaurantService = restaurantService;
        this.restaurantItemService = restaurantItemService;
        this.orderService = orderService;
        this.userService = userService;
    }

    /**
     * Renders the customer home page with optional region and cuisine filters.
     */
    @GetMapping("/customer_page")
    public String home(
            @RequestParam(name = "restaurantId", required = false) Long restaurantId,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String cuisine,
            Model model) {

        boolean hasRegion = region != null && !region.isBlank();
        boolean hasCuisine = cuisine != null && !cuisine.isBlank();

        List<RestaurantView> restaurants;

        if (hasRegion && hasCuisine) {
            restaurants = restaurantService.getRestaurantsByRegion(region.trim())
                    .stream()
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

        if (restaurantId != null) {
            restaurantService.getRestaurantById(restaurantId).ifPresent(restaurant -> {
                model.addAttribute("selectedRestaurant", restaurant);
                model.addAttribute(
                        "menuItems",
                        restaurantItemService.getItemsByRestaurantId(restaurantId)
                );
            });
        }

        return "customer/customer_page";
    }

    /**
     * Places an order for the currently authenticated customer.
     */
    @PostMapping("/order")
    public String placeOrder(
            @RequestParam("restaurantId") Long restaurantId,
            @RequestParam(name = "itemIds", required = false) List<Long> itemIds,
            @RequestParam(name = "orderType", defaultValue = "PICKUP") OrderType orderType,
            @RequestParam(name = "deliveryAddress", required = false) String deliveryAddress,
            Authentication authentication,
            Model model) {

        model.addAttribute("restaurants", restaurantService.getAllRestaurants());

        restaurantService.getRestaurantById(restaurantId).ifPresent(restaurant -> {
            model.addAttribute("selectedRestaurant", restaurant);
            model.addAttribute(
                    "menuItems",
                    restaurantItemService.getItemsByRestaurantId(restaurantId)
            );
        });

        if (itemIds == null || itemIds.isEmpty()) {
            model.addAttribute("errorMessage", "Please select at least one item.");
            return "customer/customer_page";
        }

        if (authentication == null || !authentication.isAuthenticated()) {
            model.addAttribute("errorMessage", "You must be logged in to place an order.");
            return "customer/customer_page";
        }

        String username = authentication.getName();

        try {
            Long customerId = userService.getUserIdByUsername(username);

            orderService.createOrder(
                    customerId,
                    restaurantId,
                    itemIds,
                    orderType,
                    deliveryAddress
            );

            model.addAttribute("successMessage", "Order placed successfully!");

        } catch (RuntimeException ex) {
            LOGGER.warn(
                    "Failed to place order for customer '{}' at restaurant {}: {}",
                    username,
                    restaurantId,
                    ex.getMessage()
            );

            model.addAttribute("errorMessage", ex.getMessage());
        }

        return "customer/customer_page";
    }

    /**
     * Displays only the orders belonging to the authenticated customer.
     */
    @GetMapping("/orders")
    public String myOrders(Authentication authentication, Model model) {

        if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
        Long customerId = userService.getUserIdByUsername(authentication.getName());

        List<OrderView> orders = orderService.getOrdersByCustomerId(customerId);
        model.addAttribute("orders", orders);

        return "customer/orders";
    }

    /**
     * Cancels an order after verifying its ownership through the customer ID
     * derived from the authenticated session.
     */
    @PostMapping("/orders/{orderId}/cancel")
    public String cancelOrder(
            @PathVariable int orderId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (authentication == null || !authentication.isAuthenticated()) return "redirect:/login";
        String username = authentication.getName();

        try {
            Long customerId = userService.getUserIdByUsername(username);

            orderService.cancelOrder(orderId, customerId);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Order cancelled successfully."
            );

        } catch (RuntimeException ex) {
            LOGGER.warn(
                    "Failed to cancel order {} for customer '{}': {}",
                    orderId,
                    username,
                    ex.getMessage()
            );

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    ex.getMessage()
            );
        }

        return "redirect:/customer/orders";
    }
}