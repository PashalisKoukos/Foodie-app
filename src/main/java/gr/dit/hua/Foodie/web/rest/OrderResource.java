
package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.security.ApplicationUserDetails;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.core.service.model.OrderView;
import gr.dit.hua.Foodie.web.rest.model.CreateOrderRequest;
import gr.dit.hua.Foodie.web.rest.model.UpdateOrderStatusRequest;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
 * GET /{orderId}/delivery
 * Ownership checks are delegated to OrderService.
 */
@RestController
@Tag(
        name = "Orders",
        description = "Create, retrieve, update, and track customer orders."
)
@RequestMapping(
        value = "/api/v1/orders",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class OrderResource {

    private final OrderService orderService;

    public OrderResource(final OrderService orderService) {this.orderService = orderService;}

    /**
     * Creates an order. Customers may only submit their own customer ID.
     *
     * @param request validated order details
     * @param authentication current user or integration client
     * @return HTTP 201 with the created order
     */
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

    /**
     * Returns a customer's orders after checking access to the requested ID.
     *
     * @param customerId customer to query
     * @param authentication current user or integration client
     * @return matching orders
     */
    @GetMapping("/customer/{customerId}")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('INTEGRATION_READ')")
    public List<OrderView> getOrdersByCustomer(@PathVariable final Long customerId, final Authentication authentication) {

        if (hasRole(authentication, "CUSTOMER") && !getUserId(authentication).equals(customerId)) {
            throw new AccessDeniedException("Customers can only view their own orders");
        }

        return orderService.getOrdersByCustomerId(customerId);
    }

    /**
     * Returns restaurant orders after checking ownership for owner accounts.
     *
     * @param restaurantId restaurant to query
     * @param authentication current user or integration client
     * @return matching orders
     */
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

    /**
     * Updates an order's status. When a delivery order transitions to READY,
     * the application requests a courier delivery after the order transaction
     * commits. Retrieve the persisted tracking information and estimate using
     * {@code GET /api/v1/orders/{orderId}/delivery}.
     *
     * @param orderId identifier of the order to update
     * @param request requested order status
     * @param authentication authenticated user or integration client
     * @return the order representation after the requested status update
     */
    @Operation(
            summary = "Update an order's status",
            description = "Transitions an order to a valid next status. For DELIVERY orders, "
                    + "transitioning to READY triggers courier delivery creation after commit. "
                    + "Use GET /api/v1/orders/{orderId}/delivery to retrieve the courier tracking ID and estimated arrival time."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order status updated"),
            @ApiResponse(responseCode = "400", description = "Invalid or missing status"),
            @ApiResponse(responseCode = "401", description = "Authentication is required"),
            @ApiResponse(responseCode = "403", description = "The caller cannot update this order"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "The status transition is not allowed. Conflict")
    })
    @PatchMapping(value = "/{orderId}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('OWNER') or hasRole('INTEGRATION_WRITE')")
    public ResponseEntity<OrderView> updateOrderStatus(
            @Parameter(description = "ID of the order whose status will be changed", example = "1")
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

    /**
     * Cancels an eligible order using the authenticated customer ID or the
     * customer ID supplied by an integration client.
     *
     * @param orderId order to cancel
     * @param customerId customer ID for integration clients
     * @param authentication current user or integration client
     * @return the updated order
     */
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

    /**
     * Retrieves the current courier status, tracking identifier, and estimated
     * delivery time for an order that has already been dispatched to the courier.
     *
     * @param orderId identifier of the order to inspect
     * @param authentication authenticated user or integration client
     * @return the courier tracking and estimate response
     */
    @Operation(
            summary = "Get courier delivery status and estimation arrival time",
            description = "Returns the tracking ID, courier status, and estimated minutes for an "
                    + "existing delivery. A courier delivery is created when a DELIVERY order becomes READY. "
                    + "Call this endpoint after the READY transition has completed."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Courier delivery information returned"),
            @ApiResponse(responseCode = "401", description = "Authentication is required"),
            @ApiResponse(responseCode = "403", description = "The caller cannot view this order"),
            @ApiResponse(responseCode = "404", description = "Order not found"),
            @ApiResponse(responseCode = "409", description = "No courier delivery exists for this order"),
            @ApiResponse(responseCode = "502", description = "Courier returned inconsistent data")
    })
    @GetMapping("/{orderId}/delivery")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('OWNER') or hasRole('INTEGRATION_READ')")
    public CourierDeliveryResponse getCourierDelivery(
            @Parameter(description = "ID of the order to retrieve courier details for", example = "1")
            @PathVariable final int orderId,
            final Authentication authentication) {

        if (hasRole(authentication, "CUSTOMER")) {
            orderService.checkCustomerOrderOwnership(orderId, getUserId(authentication));
        } else if (hasRole(authentication, "OWNER")) {
            orderService.checkOrderOwnership(orderId, getUserId(authentication));
        }
        return orderService.getCourierDelivery(orderId);
    }


}
