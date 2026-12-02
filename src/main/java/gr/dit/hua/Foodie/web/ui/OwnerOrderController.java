
package gr.dit.hua.Foodie.web.ui;

import gr.dit.hua.Foodie.core.model.OrderStatus;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.core.service.RestaurantService;
import gr.dit.hua.Foodie.core.service.model.OrderView;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * MVC controller for viewing and managing incoming restaurant orders
 * under {@code /owner/orders}.
 */
@Controller
@RequestMapping("/owner/orders")
public class OwnerOrderController {

    private static final Logger log = LoggerFactory.getLogger(OwnerOrderController.class);
    private final RestaurantService restaurantService;
    private final OrderService orderService;

    public OwnerOrderController(RestaurantService restaurantService, OrderService orderService) {
        this.restaurantService = restaurantService;
        this.orderService = orderService;
    }

    /**
     * Renders the orders management page for the authenticated owner.
     *
     * @param authentication current owner's authentication
     * @param model Spring MVC model
     * @return owner orders page
     */
    @GetMapping
    public String ordersPage(Authentication authentication, Model model) {

        //1. Get the authenticated owner's username
        String username = authentication.getName();

        //2. Find the restaurant that belongs to this owner
        RestaurantView restaurant =
                restaurantService.getRestaurantByOwnerUsername(username);

        model.addAttribute("restaurant", restaurant);

        //3. Get only the orders of this restaurant
        if (restaurant != null) {
            List<OrderView> orders =
                    orderService.getOrdersByRestaurantId(restaurant.id());

            model.addAttribute("orders", orders);
        } else {
            model.addAttribute("orders", List.of());
        }

        return "owner/orders";
    }

    /**
     * Accepts a pending order belonging to the authenticated owner's restaurant.
     */
    @PostMapping("/{orderId}/accept")
    public String acceptOrder(@PathVariable Long orderId, Authentication authentication, RedirectAttributes redirectAttributes) {

        String username = authentication.getName();

        try {
            //1. Find the restaurant belonging to the authenticated owner
            RestaurantView restaurant = restaurantService.getRestaurantByOwnerUsername(username);

            if (restaurant == null ||
                    !isOrderOwnedByRestaurant(orderId, restaurant.id())) {
                throw new IllegalArgumentException(
                        "Order does not belong to your restaurant");
            }

            //2. Accept the order using the existing status transition rules
            orderService.updateOrderStatus(Math.toIntExact(orderId), OrderStatus.ACCEPTED);

            redirectAttributes.addFlashAttribute(
                    "successMessage", "Order #" + orderId + " accepted.");

        } catch (RuntimeException ex) {
            log.warn("Failed to accept order {} by owner '{}': {}",
                    orderId, username, ex.getMessage());

            redirectAttributes.addFlashAttribute(
                    "errorMessage", ex.getMessage());
        }

        return "redirect:/owner/orders";
    }

    /**
     * Rejects a pending order belonging to the authenticated owner's restaurant.
     */
    @PostMapping("/{orderId}/reject")
    public String rejectOrder(@PathVariable Long orderId, Authentication authentication, RedirectAttributes redirectAttributes) {
        String username = authentication.getName();

        try {
            //1. Find the restaurant belonging to the authenticated owner
            RestaurantView restaurant =
                    restaurantService.getRestaurantByOwnerUsername(username);

            if (restaurant == null ||
                    !isOrderOwnedByRestaurant(orderId, restaurant.id())) {
                throw new IllegalArgumentException(
                        "Order does not belong to your restaurant");
            }

            //2. Reject the order using the existing status transition rules
            orderService.updateOrderStatus(Math.toIntExact(orderId), OrderStatus.REJECTED);

            redirectAttributes.addFlashAttribute("successMessage", "Order #" + orderId + " rejected.");

        } catch (RuntimeException ex) {
            log.warn("Failed to reject order {} by owner '{}': {}", orderId, username, ex.getMessage());

            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/owner/orders";
    }

    /**
     * Updates the status of an order belonging to the authenticated owner's restaurant.
     */
    @PostMapping("/{orderId}/status")
    public String updateStatus(@PathVariable Long orderId, @RequestParam("status") String status, Authentication authentication, RedirectAttributes redirectAttributes) {
        String username = authentication.getName();

        try {
            //1. Find the restaurant belonging to the authenticated owner
            RestaurantView restaurant = restaurantService.getRestaurantByOwnerUsername(username);

            if (restaurant == null || !isOrderOwnedByRestaurant(orderId, restaurant.id())) {
                throw new IllegalArgumentException("Order does not belong to your restaurant");
            }

            //2. Convert the submitted status into OrderStatus
            OrderStatus newStatus = OrderStatus.valueOf(status);

            //3. Update the order using the existing transition rules
            orderService.updateOrderStatus(Math.toIntExact(orderId), newStatus);

            redirectAttributes.addFlashAttribute("successMessage", "Order #" + orderId + " updated to " + newStatus + ".");

        } catch (RuntimeException ex) {
            log.warn("Failed to update status for order {} to '{}' by owner '{}': {}", orderId, status, username, ex.getMessage());

            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/owner/orders";
    }

    /**
     * Checks whether an order belongs to the specified restaurant.
     * for security reasons
     * @param orderId order identifier
     * @param restaurantId authenticated owner's restaurant identifier
     * @return true if the order belongs to this restaurant
     */
    private boolean isOrderOwnedByRestaurant(Long orderId, Long restaurantId) {

        //1. Get the orders belonging to this restaurant
        List<OrderView> orders = orderService.getOrdersByRestaurantId(restaurantId);

        //2. Check whether the requested order exists in this restaurant's orders
        return orders.stream().anyMatch(order -> order.id().equals(orderId));
    }
}
