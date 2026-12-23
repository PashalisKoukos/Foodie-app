package gr.dit.hua.Foodie.core.service.impl;

import gr.dit.hua.Foodie.core.model.*;
import gr.dit.hua.Foodie.core.port.CourierPort;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.repository.OrderRepository;
import gr.dit.hua.Foodie.core.repository.RestaurantItemRepository;
import gr.dit.hua.Foodie.core.repository.RestaurantRepository;
import gr.dit.hua.Foodie.core.repository.UserRepository;
import gr.dit.hua.Foodie.core.service.mapper.OrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the business rules of OrderServiceImpl.
 * The repositories are mocks, so no database is needed and the tests run in milliseconds.
 * Rules covered: 1 (closed restaurant), 2 (minimum amount), 3 and 5 (legal status changes), 4 (availability).
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock private OrderRepository orderRepository;
    @Mock private UserRepository userRepository;
    @Mock private RestaurantRepository restaurantRepository;
    @Mock private RestaurantItemRepository itemRepository;
    @Mock private OrderMapper orderMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private CourierPort courierPort;

    @InjectMocks
    private OrderServiceImpl orderService;

    /**
     * The owner of a restaurant may access its order. This exercises the
     * service-level ownership check used by the owner API before an update.
     */
    @Test
    void restaurantOwnerCanAccessOrder() {
        User owner = new User("owner", "owner@example.test", "+306900000002", "hash", Role.OWNER);
        ReflectionTestUtils.setField(owner, "id", 7L);
        Restaurant restaurant = new Restaurant("Test", "Greek", "Athens", "Street",
                true, new BigDecimal("5.00"), owner);
        Order order = new Order();
        order.setRestaurant(restaurant);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertDoesNotThrow(() -> orderService.checkOrderOwnership(1, 7L));
    }

    /**
     * An unrelated owner receives 404 for an order belonging to another
     * restaurant. The same response avoids disclosing the order's existence.
     */
    @Test
    void anotherOwnerCannotAccessOrder() {
        User owner = new User("owner", "owner@example.test", "+306900000002", "hash", Role.OWNER);
        ReflectionTestUtils.setField(owner, "id", 7L);
        Restaurant restaurant = new Restaurant("Test", "Greek", "Athens", "Street",
                true, new BigDecimal("5.00"), owner);
        Order order = new Order();
        order.setRestaurant(restaurant);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.checkOrderOwnership(1, 8L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    /**
     * The customer identifier supplied for cancellation must match the order
     * owner. A foreign order must remain unchanged after the rejection.
     */
    @Test
    void anotherCustomerCannotCancelOrder() {
        User customer = customer();
        ReflectionTestUtils.setField(customer, "id", 7L);
        Order order = new Order();
        order.setCustomer(customer);
        order.setStatus(OrderStatus.PENDING);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.cancelOrder(1, 8L));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        verify(orderRepository, never()).save(any());
    }

    private Order trackedOrder() {
        Order order = new Order();
        order.setId(1L);
        order.setCourierTrackingId("TRK-123");
        order.setStatus(OrderStatus.DISPATCH_PENDING);
        return order;
    }

    /**
     * A matching Courier response updates the stored order status and estimate.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void courierStatusRefreshUpdatesOrder() {
        Order order = trackedOrder();
        CourierDeliveryResponse response = new CourierDeliveryResponse("TRK-123", 1L, "IN_TRANSIT", 15);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(courierPort.getDeliveryStatus("TRK-123")).thenReturn(response);

        assertEquals(response, orderService.getCourierDelivery(1));
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, order.getStatus());
        assertEquals(15, order.getCourierEstimatedMinutes());
        verify(orderRepository).save(order);
    }

    /**
     * A response for another order is rejected before any update is saved.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void courierStatusRefreshRejectsMismatchedOrder() {
        Order order = trackedOrder();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(courierPort.getDeliveryStatus("TRK-123")).thenReturn(
                new CourierDeliveryResponse("TRK-123", 2L, "IN_TRANSIT", 15));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.getCourierDelivery(1));
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        assertEquals(OrderStatus.DISPATCH_PENDING, order.getStatus());
        verify(orderRepository, never()).save(any());
    }

    /**
     * A valid delivered callback advances the order to DELIVERED.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void courierCallbackMarksOrderDelivered() {
        Order order = trackedOrder();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        orderService.applyCourierCallback(new CourierDeliveryResponse("TRK-123", 1L, "DELIVERED", 0));
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        verify(orderRepository).save(order);
    }

    /**
     * A callback with an unrelated tracking ID is rejected without saving.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void courierCallbackRejectsMismatchedTrackingId() {
        Order order = trackedOrder();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> orderService.applyCourierCallback(new CourierDeliveryResponse("OTHER", 1L, "DELIVERED", 0)));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(OrderStatus.DISPATCH_PENDING, order.getStatus());
        verify(orderRepository, never()).save(any());
    }

    // ---------- helpers ----------

    private User customer() {
        return new User("maria", "maria@test.com", "+306900000001", "hash", Role.CUSTOMER);
    }

    private Restaurant restaurant(boolean open, String minimumOrder) {
        User owner = new User("owner1", "owner1@test.com", "+306900000002", "hash", Role.OWNER);
        return new Restaurant("Test Greek House", "Greek", "Athens", "Test Street 1",
                open, new BigDecimal(minimumOrder), owner);
    }

    private RestaurantItem item(Restaurant restaurant, String price, boolean available) {
        return new RestaurantItem("Moussaka", "Eggplant and beef", new BigDecimal(price),
                available, restaurant);
    }

    // a customer and a restaurant that the service can find
    private Restaurant stubCustomerAndRestaurant(boolean open, String minimumOrder) {
        Restaurant restaurant = restaurant(open, minimumOrder);

        // Το mock repository επιστρέφει εστιατόριο με ID 10.
        ReflectionTestUtils.setField(restaurant, "id", 10L);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer()));

        when(restaurantRepository.findById(10L))
                .thenReturn(Optional.of(restaurant));

        return restaurant;
    }

    //Rule 1: closed restaurant

    /**
     * A closed restaurant rejects a new order without saving it.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void closedRestaurantRejectsOrder() {
        stubCustomerAndRestaurant(false, "5.00");

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> orderService.createOrder(1L, 10L, List.of(100L), OrderType.PICKUP, null));

        assertTrue(ex.getMessage().contains("not open"));
        verify(orderRepository, never()).save(any());   // nothing was written
    }

    //Rule 2: minimum order amount (invalid and valid)

    /**
     * An order below the restaurant minimum is rejected.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void amountBelowMinimumRejectsOrder() {
        Restaurant restaurant = stubCustomerAndRestaurant(true, "10.00");
        when(itemRepository.findById(100L)).thenReturn(Optional.of(item(restaurant, "4.00", true)));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> orderService.createOrder(1L, 10L, List.of(100L), OrderType.PICKUP, null));

        assertNotNull(ex);
        verify(orderRepository, never()).save(any());
    }

    /**
     * An order exactly at the minimum is accepted and stores the expected total.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void amountEqualToMinimumIsAccepted() {
        Restaurant restaurant = stubCustomerAndRestaurant(true, "10.00");
        when(itemRepository.findById(100L)).thenReturn(Optional.of(item(restaurant, "10.00", true)));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.createOrder(1L, 10L, List.of(100L), OrderType.PICKUP, null);

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertEquals(0, new BigDecimal("10.00").compareTo(saved.getValue().getTotalPrice()));
        assertEquals(OrderStatus.PENDING, saved.getValue().getStatus());
    }

    //Rule 4: unavailable item

    /**
     * An unavailable menu item prevents order creation.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void unavailableItemRejectsOrder() {
        Restaurant restaurant = stubCustomerAndRestaurant(true, "5.00");
        when(itemRepository.findById(100L)).thenReturn(Optional.of(item(restaurant, "12.00", false)));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> orderService.createOrder(1L, 10L, List.of(100L), OrderType.PICKUP, null));

        assertNotNull(ex);
        verify(orderRepository, never()).save(any());
    }

    //Rules 3 and 5: legal status changes

    private Order orderWithStatus(OrderStatus status) {
        Order order = new Order();
        order.setStatus(status);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        return order;
    }

    /**
     * An invalid order status transition is rejected.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void illegalStatusChangeIsRejected() {
        orderWithStatus(OrderStatus.PENDING);

        // a new order cannot jump straight to DELIVERED
        assertThrows(RuntimeException.class, () -> orderService.updateOrderStatus(1, OrderStatus.DELIVERED));

        verify(orderRepository, never()).save(any());
    }

    /**
     * An order already out for delivery cannot be cancelled or modified.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void orderOutForDeliveryCannotBeCancelledOrModified() {
        Order order = orderWithStatus(OrderStatus.OUT_FOR_DELIVERY);

        assertThrows(RuntimeException.class,
                () -> orderService.updateOrderStatus(1, OrderStatus.CANCELLED));
        assertThrows(RuntimeException.class,
                () -> orderService.updateOrderStatus(1, OrderStatus.PREPARING));

        assertEquals(OrderStatus.OUT_FOR_DELIVERY, order.getStatus()); // unchanged
        verify(orderRepository, never()).save(any());
    }

    /**
     * An allowed status transition updates the order.
     *
     * Repository and external dependencies are mocked to isolate the business rule.
     */
    @Test
    void legalStatusChangeIsAccepted() {
        Order order = orderWithStatus(OrderStatus.PENDING);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        orderService.updateOrderStatus(1, OrderStatus.ACCEPTED);

        assertEquals(OrderStatus.ACCEPTED, order.getStatus());
    }

}
