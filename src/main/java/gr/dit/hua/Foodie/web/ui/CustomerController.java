
package gr.dit.hua.Foodie.web.ui;

import gr.dit.hua.Foodie.core.model.OrderStatus;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Handles customer-facing MVC requests, including restaurant browsing,
 * order creation, order history, and order cancellation.
 */
@Controller
@RequestMapping("/customer")
public class CustomerController {

    private static final Logger LOGGER = LoggerFactory.getLogger(CustomerController.class);

    private final RestaurantService restaurantService;
    private final RestaurantItemService restaurantItemService;
    private final OrderService orderService;
    private final UserService userService;

    /**
     * Creates the customer controller with its required services.
     *
     * @param restaurantService service for restaurant operations
     * @param restaurantItemService service for restaurant menu items
     * @param orderService service for order operations
     * @param userService service for user operations
     */
    public CustomerController(RestaurantService restaurantService, RestaurantItemService restaurantItemService, OrderService orderService, UserService userService) {
        this.restaurantService = restaurantService;
        this.restaurantItemService = restaurantItemService;
        this.orderService = orderService;
        this.userService = userService;
    }

    /**
     * Displays the customer home page with optional restaurant filters.
     *
     * @param restaurantId optional restaurant identifier
     * @param region optional region filter
     * @param cuisine optional cuisine filter
     * @param model MVC model
     * @return customer home page
     */
    @GetMapping("/customer_page")
    public String home(@RequestParam(name = "restaurantId", required = false) Long restaurantId, @RequestParam(required = false) String region, @RequestParam(required = false) String cuisine, Model model) {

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
     * Creates an order for the currently authenticated customer.
     *
     * @param restaurantId identifier of the selected restaurant
     * @param itemIds identifiers of the selected menu items
     * @param orderType pickup or delivery
     * @param deliveryAddress delivery address when delivery is selected
     * @param authentication current authentication context
     * @param model MVC model
     * @return customer home page with the operation result
     */
    @PostMapping("/order")
    public String placeOrder(
            @RequestParam("restaurantId") Long restaurantId,
            @RequestParam(name = "itemIds", required = false) List<Long> itemIds,
            @RequestParam(name = "orderType", defaultValue = "PICKUP") OrderType orderType,
            @RequestParam(name = "deliveryAddress", required = false) String deliveryAddress,
            Authentication authentication,
            Model model,
            RedirectAttributes redirectAttributes) {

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

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Order placed successfully!"
            );
            return "redirect:/customer/orders";

        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Failed to place order for customer '{}' at restaurant {}",
                    username,
                    restaurantId,
                    exception
            );

            model.addAttribute("errorMessage", getSafeErrorMessage(exception));
        }

        return "customer/customer_page";
    }

    /**
     * Displays the customer's orders, refreshing active courier deliveries
     * when the page is loaded. Keeps stored information if the courier is unavailable.
     *
     * @param authentication current authentication context
     * @param model MVC model
     * @return customer orders page or login redirect
     */
    @GetMapping("/orders")
    public String myOrders(Authentication authentication, Model model) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        Long customerId = userService.getUserIdByUsername(authentication.getName());

        List<OrderView> orders = orderService.getOrdersByCustomerId(customerId);
        // Only active deliveries need a remote status lookup. If it fails, keep
        // the stored order data available to the customer.
        boolean refreshed = false;
        for (OrderView order : orders) {
            if (order.orderType() != OrderType.DELIVERY
                    || order.courierTrackingId() == null || order.courierTrackingId().isBlank()
                    || (order.status() != OrderStatus.DISPATCH_PENDING
                    && order.status() != OrderStatus.OUT_FOR_DELIVERY)) {
                continue;
            }

            try {
                orderService.getCourierDelivery(Math.toIntExact(order.id()));
                refreshed = true;
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not refresh courier delivery for order {}", order.id(), exception);
            }
        }

        // Reload the views after successful updates so the cards show the latest values.
        if (refreshed) {
            orders = orderService.getOrdersByCustomerId(customerId);
        }
        model.addAttribute("orders", orders);

        return "customer/orders";
    }

    /**
     * Cancels an order after verifying ownership through the authenticated user.
     *
     * @param orderId identifier of the order to cancel
     * @param authentication current authentication context
     * @param redirectAttributes attributes for the redirect response
     * @return redirect to the customer orders page
     */
    @PostMapping("/orders/{orderId}/cancel")
    public String cancelOrder(
            @PathVariable int orderId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        String username = authentication.getName();

        try {
            Long customerId = userService.getUserIdByUsername(username);

            orderService.cancelOrder(orderId, customerId);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Order cancelled successfully."
            );

        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Failed to cancel order {} for customer '{}'",
                    orderId,
                    username,
                    exception
            );

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    getSafeErrorMessage(exception)
            );
        }

        return "redirect:/customer/orders";
    }

    /**
     * Returns a user-safe error message without exposing internal exception details.
     *
     * @param exception exception raised during request processing
     * @return a safe message suitable for display in the customer interface
     */
    private String getSafeErrorMessage(RuntimeException exception) {

        if (exception instanceof ResponseStatusException statusException) {
            String reason = statusException.getReason();

            if (reason != null && !reason.isBlank()) {
                return reason;
            }
        }

        return "An unexpected error occurred. Please try again later.";
    }
}
