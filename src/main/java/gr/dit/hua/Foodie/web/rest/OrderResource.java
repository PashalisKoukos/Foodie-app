
package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.security.ApplicationUserDetails;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.core.service.model.OrderView;
import gr.dit.hua.Foodie.web.rest.model.CreateOrderRequest;
import gr.dit.hua.Foodie.web.rest.model.UpdateOrderStatusRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * Base path: /api/v1/orders
 * Roles: CUSTOMER, OWNER, INTEGRATION_READ, INTEGRATION_WRITE
 * Endpoints:
 * POST /
 * GET /customer/{customerId}
 * GET /restaurant/{restaurantId}
 * PATCH /{orderId}/status
 * POST /{orderId}/cancellation
 * Ownership checks are delegated to OrderService.
 */
@RestController
@RequestMapping(
        value = "/api/v1/orders",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class OrderResource {

    private final OrderService orderService;

    public OrderResource(final OrderService orderService) {this.orderService = orderService;}

    // Creates a new order and ensures customers can only order for themselves.
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('INTEGRATION_WRITE')")
    public ResponseEntity<OrderView> createOrder(@Valid @RequestBody final CreateOrderRequest request, final Authentication authentication) {

        if (hasRole(authentication, "CUSTOMER")) {final Long authenticatedCustomerId = getUserId(authentication);

            if (!authenticatedCustomerId.equals(request.customerId())) {
                throw new AccessDeniedException("Customers can only create orders for themselves");
            }
        }

        final OrderView order = orderService.createOrder(
                request.customerId(),
                request.restaurantId(),
                request.itemIds(),
                request.orderType(),
                request.deliveryAddress()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    // Returns orders belonging to a customer.
    @GetMapping("/customer/{customerId}")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('INTEGRATION_READ')")
    public List<OrderView> getOrdersByCustomer(@PathVariable final Long customerId, final Authentication authentication) {

        if (hasRole(authentication, "CUSTOMER") && !getUserId(authentication).equals(customerId)) {
            throw new AccessDeniedException("Customers can only view their own orders");
        }

        return orderService.getOrdersByCustomerId(customerId);
    }

    // Returns orders belonging to a restaurant after checking owner access.
    @GetMapping("/restaurant/{restaurantId}")
    @PreAuthorize("hasRole('OWNER') or hasRole('INTEGRATION_READ')")
    public List<OrderView> getOrdersByRestaurant(@PathVariable final Long restaurantId, final Authentication authentication) {

        if (hasRole(authentication, "OWNER")) {
            orderService.checkRestaurantOwnership(
                    restaurantId,
                    getUserId(authentication)
            );
        }

        return orderService.getOrdersByRestaurantId(restaurantId);
    }

    // Updates an order's status after checking restaurant ownership.
    @PatchMapping(
            value = "/{orderId}/status",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    @PreAuthorize("hasRole('OWNER') or hasRole('INTEGRATION_WRITE')")
    public ResponseEntity<OrderView> updateOrderStatus(
            @PathVariable final int orderId,
            @Valid @RequestBody final UpdateOrderStatusRequest request,
            final Authentication authentication) {

        if (hasRole(authentication, "OWNER")) {
            orderService.checkOrderOwnership(orderId, getUserId(authentication));
        }

        final OrderView updatedOrder = orderService.updateOrderStatus(
                orderId,
                request.status()
        );

        return ResponseEntity.ok(updatedOrder);
    }

    // Cancels an order using the authenticated customer or integration customer ID.
    @PostMapping("/{orderId}/cancellation")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('INTEGRATION_WRITE')")
    public ResponseEntity<OrderView> cancelOrder(
            @PathVariable final int orderId,
            @RequestParam(required = false) final Long customerId,
            final Authentication authentication) {

        final Long effectiveCustomerId;

        if (hasRole(authentication, "CUSTOMER")) {
            effectiveCustomerId = getUserId(authentication);
        } else {
            if (customerId == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "customerId is required for integration clients"
                );
            }

            effectiveCustomerId = customerId;
        }
        final OrderView cancelledOrder = orderService.cancelOrder(orderId, effectiveCustomerId);
        return ResponseEntity.ok(cancelledOrder);
    }

    // Extracts the authenticated user's ID.
    private Long getUserId(final Authentication authentication) {

        if (authentication == null || !(authentication.getPrincipal() instanceof ApplicationUserDetails userDetails)) {
            throw new AccessDeniedException("Invalid user principal");
        }
        return userDetails.userId();
    }

    // Checks whether the authentication context contains the given role.
    private boolean hasRole(final Authentication authentication, final String role) {

        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_" + role));
    }

    @GetMapping("/{orderId}/delivery")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('OWNER') or hasRole('INTEGRATION_READ')")
    public CourierDeliveryResponse getCourierDelivery(
            @PathVariable final int orderId,
            final Authentication authentication) {

        if (hasRole(authentication, "CUSTOMER")) {
            orderService.checkCustomerOrderOwnership(
                    orderId,
                    getUserId(authentication)
            );
        } else if (hasRole(authentication, "OWNER")) {
            orderService.checkOrderOwnership(
                    orderId,
                    getUserId(authentication)
            );
        }

        return orderService.getCourierDelivery(orderId);
    }


}
