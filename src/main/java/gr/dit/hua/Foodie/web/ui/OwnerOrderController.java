
package gr.dit.hua.Foodie.web.ui;

import gr.dit.hua.Foodie.core.model.OrderStatus;
import gr.dit.hua.Foodie.core.security.ApplicationUserDetails;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.core.service.RestaurantService;
import gr.dit.hua.Foodie.core.service.model.OrderView;
import gr.dit.hua.Foodie.core.service.model.RestaurantView;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * MVC controller responsible for displaying and managing restaurant orders
 * under {@code /owner/orders}.
 * Order ownership validation is delegated to the service layer.
 */
@Controller
@RequestMapping("/owner/orders")
public class OwnerOrderController {

    private static final Logger LOGGER = LoggerFactory.getLogger(OwnerOrderController.class);

    private final RestaurantService restaurantService;
    private final OrderService orderService;

    /**
     * Creates the controller with its required services.
     *
     * @param restaurantService service for restaurant operations
     * @param orderService service for order operations
     */
    public OwnerOrderController(RestaurantService restaurantService, OrderService orderService) {
        this.restaurantService = restaurantService;
        this.orderService = orderService;
    }

    /**
     * Displays the orders belonging to the authenticated owner's restaurant.
     *
     * @param authentication current authentication context
     * @param model MVC model
     * @return owner orders view
     */
    @GetMapping
    public String ordersPage(Authentication authentication, Model model) {

        String username = authentication.getName();
        RestaurantView restaurant = restaurantService.getRestaurantByOwnerUsername(username);
        model.addAttribute("restaurant", restaurant);

        if (restaurant != null) {
            List<OrderView> orders = orderService.getOrdersByRestaurantId(restaurant.id());
            model.addAttribute("orders", orders);
        } else {
            model.addAttribute("orders", List.of());
        }

        return "owner/orders";
    }

    /**
     * Accepts a pending order after verifying that it belongs
     * to the authenticated owner.
     *
     * @param orderId identifier of the order to accept
     * @param authentication current authentication context
     * @param redirectAttributes attributes for the redirect response
     * @return redirect to the owner orders page
     */
    @PostMapping("/{orderId}/accept")
    public String acceptOrder(@PathVariable Long orderId, Authentication authentication, RedirectAttributes redirectAttributes) {
        String username = authentication.getName();

        try {
            Long ownerId = getAuthenticatedOwnerId(authentication);

            orderService.checkOrderOwnership(
                    Math.toIntExact(orderId),
                    ownerId
            );

            orderService.updateOrderStatus(
                    Math.toIntExact(orderId),
                    OrderStatus.ACCEPTED
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Order #" + orderId + " accepted."
            );

        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Failed to accept order {} by owner '{}': {}",
                    orderId,
                    username,
                    exception.getMessage()
            );

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );
        }

        return "redirect:/owner/orders";
    }

    /**
     * Rejects a pending order after verifying that it belongs
     * to the authenticated owner.
     *
     * @param orderId identifier of the order to reject
     * @param authentication current authentication context
     * @param redirectAttributes attributes for the redirect response
     * @return redirect to the owner orders page
     */
    @PostMapping("/{orderId}/reject")
    public String rejectOrder(@PathVariable Long orderId, Authentication authentication, RedirectAttributes redirectAttributes) {
        String username = authentication.getName();

        try {
            Long ownerId = getAuthenticatedOwnerId(authentication);

            orderService.checkOrderOwnership(
                    Math.toIntExact(orderId),
                    ownerId
            );

            orderService.updateOrderStatus(
                    Math.toIntExact(orderId),
                    OrderStatus.REJECTED
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Order #" + orderId + " rejected."
            );

        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Failed to reject order {} by owner '{}': {}",
                    orderId,
                    username,
                    exception.getMessage()
            );

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );
        }

        return "redirect:/owner/orders";
    }

    /**
     * Updates an order's status after verifying that it belongs
     * to the authenticated owner.
     *
     * @param orderId identifier of the order to update
     * @param status requested order status
     * @param authentication current authentication context
     * @param redirectAttributes attributes for the redirect response
     * @return redirect to the owner orders page
     */
    @PostMapping("/{orderId}/status")
    public String updateStatus(
            @PathVariable Long orderId,
            @RequestParam("status") String status,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        String username = authentication.getName();

        try {
            Long ownerId = getAuthenticatedOwnerId(authentication);

            orderService.checkOrderOwnership(
                    Math.toIntExact(orderId),
                    ownerId
            );

            OrderStatus newStatus = OrderStatus.valueOf(status);

            orderService.updateOrderStatus(
                    Math.toIntExact(orderId),
                    newStatus
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Order #" + orderId + " updated to " + newStatus + "."
            );

        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Failed to update status for order {} to '{}' by owner '{}': {}",
                    orderId,
                    status,
                    username,
                    exception.getMessage()
            );

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );
        }

        return "redirect:/owner/orders";
    }

    /**
     * Extracts the authenticated owner's database identifier.
     *
     * @param authentication current authentication context
     * @return authenticated owner's user identifier
     * @throws AccessDeniedException if the authentication principal is invalid
     */
    private Long getAuthenticatedOwnerId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof ApplicationUserDetails userDetails)) throw new AccessDeniedException("Invalid owner authentication.");
        return userDetails.userId();
    }
}
