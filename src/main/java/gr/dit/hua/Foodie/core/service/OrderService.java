package gr.dit.hua.Foodie.core.service;

import gr.dit.hua.Foodie.core.model.OrderStatus;
import gr.dit.hua.Foodie.core.model.OrderType;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.service.model.OrderView;

import java.util.List;

/**
 * Defines business operations for creating and managing orders.
 */
public interface OrderService {
    /** Creates and persists an order for a customer. */
    OrderView createOrder(Long customerId, Long restaurantId, List<Long> itemIds, OrderType orderType, String deliveryAddress);

    /** Returns the orders placed by the specified customer. */
    List<OrderView> getOrdersByCustomerId(Long customerId);

    /** Returns the orders received by the specified restaurant. */
    List<OrderView> getOrdersByRestaurantId(Long restaurantId);

    /** Applies a valid status transition and publishes events for relevant transitions. */
    OrderView updateOrderStatus(int orderId, OrderStatus newStatus);

    /** Cancels an order when it is still eligible for customer cancellation. */
    OrderView cancelOrder(int orderId, Long customerId);

    /** Verifies that the specified owner may access the order. */
    void checkOrderOwnership(int orderId, Long ownerId);

    /** Verifies that the specified owner may manage the restaurant. */
    void checkRestaurantOwnership(Long restaurantId, Long ownerId);

    /** Persists the courier tracking ID, status, and estimated delivery time. */
    void recordCourierDispatch(Long orderId, String trackingId, String courierStatus, int estimatedMinutes) ;

    /** Verifies that the specified customer owns the order. */
    void checkCustomerOrderOwnership(int orderId, Long customerId);

    /** Retrieves and persists the latest courier details for an order. */
    CourierDeliveryResponse getCourierDelivery(int orderId) ;

    /** Applies a delivery status update received from the courier callback. */
    void applyCourierCallback(CourierDeliveryResponse response);

}
