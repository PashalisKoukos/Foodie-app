package gr.dit.hua.Foodie.core.service.impl;

import gr.dit.hua.Foodie.core.model.Order;
import gr.dit.hua.Foodie.core.model.OrderItem;
import gr.dit.hua.Foodie.core.model.OrderStatus;
import gr.dit.hua.Foodie.core.model.OrderType;
import gr.dit.hua.Foodie.core.model.Restaurant;
import gr.dit.hua.Foodie.core.model.RestaurantItem;
import gr.dit.hua.Foodie.core.model.User;
import gr.dit.hua.Foodie.core.port.CourierPort;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.repository.OrderRepository;
import gr.dit.hua.Foodie.core.repository.RestaurantItemRepository;
import gr.dit.hua.Foodie.core.repository.RestaurantRepository;
import gr.dit.hua.Foodie.core.repository.UserRepository;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.core.service.event.OrderCreatedEvent;
import gr.dit.hua.Foodie.core.service.event.OrderReadyEvent;
import gr.dit.hua.Foodie.core.service.mapper.OrderMapper;
import gr.dit.hua.Foodie.core.service.model.OrderView;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Implements order operations and enforces the order business rules.
 */
@Service
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final RestaurantRepository restaurantRepository;
    private final RestaurantItemRepository itemRepository;
    private final OrderMapper orderMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final CourierPort courierPort ;

    public OrderServiceImpl(final RestaurantItemRepository itemRepository, final OrderRepository orderRepository, final UserRepository userRepository, final RestaurantRepository restaurantRepository, final OrderMapper orderMapper, final ApplicationEventPublisher eventPublisher, final CourierPort courierPort) {
        this.itemRepository = itemRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.restaurantRepository = restaurantRepository;
        this.orderMapper = orderMapper;
        this.eventPublisher = eventPublisher;
        this.courierPort = courierPort ;
    }

    /**
     * Creates an order after validating the customer, restaurant, selected items,
     * restaurant availability, minimum order amount, and delivery information.
     * Publishes an event that sends a confirmation SMS after the transaction commits.
     *
     * @param customerId ID of the customer placing the order
     * @param restaurantId ID of the restaurant receiving the order
     * @param itemIds IDs of the selected restaurant items
     * @param orderType whether the order is for delivery or pickup
     * @param deliveryAddress delivery address; required for delivery orders
     * @return a view of the newly persisted order
     * @throws ResponseStatusException if an input is invalid, an entity is missing,
     * or a business rule prevents order creation
     */
    @Override
    @Transactional
    public OrderView createOrder(final Long customerId, final Long restaurantId, final List<Long> itemIds, final OrderType orderType, final String deliveryAddress) {

        if (customerId == null || customerId <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid customer ID is required");
        if (restaurantId == null || restaurantId <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid restaurant ID is required");
        if (itemIds == null || itemIds.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one item is required");
        if (itemIds.stream().anyMatch(itemId -> itemId == null || itemId <= 0)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All item IDs must be positive");
        if (orderType == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order type is required");


        User customer = userRepository.findById(customerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
        Restaurant restaurant = restaurantRepository.findById(restaurantId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Restaurant not found"));

        if (!restaurant.isOpen()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Restaurant not open. Cannot create order");

        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();

        for (Long itemId : itemIds) {
            RestaurantItem item = itemRepository.findById(itemId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));

            if (item.getRestaurantBelongsTo() == null || !item.getRestaurantBelongsTo().getId().equals(restaurantId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Item does not belong to the selected restaurant");
            }
            if (!item.isAvailable()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Item not available: " + item.getName());
            }

            items.add(new OrderItem(item, 1, item.getPrice()));
            total = total.add(item.getPrice());
        }

        if (total.compareTo(restaurant.getMinimumOrderAmount()) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order amount too low. Cannot create order");
        }
        if (orderType == OrderType.DELIVERY && (deliveryAddress == null || deliveryAddress.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Delivery address is required");
        }

        Order order = new Order();
        order.setCustomer(customer);
        order.setRestaurant(restaurant);
        items.forEach(order::addItem);
        order.setTotalPrice(total);
        order.setStatus(OrderStatus.PENDING);
        order.setOrderType(orderType);
        order.setDeliveryAddress(orderType == OrderType.DELIVERY ? deliveryAddress.trim() : null);

        Order savedOrder = orderRepository.save(order);
        // The listener publishes the SMS only after this transaction commits.
        eventPublisher.publishEvent(new OrderCreatedEvent(
                savedOrder.getId(),
                customer.getMobilePhoneNumber(),
                restaurant.getName(),
                savedOrder.getTotalPrice()
        ));

        return orderMapper.convertOrderToOrderView(savedOrder);
    }

    @Override
    public List<OrderView> getOrdersByCustomerId(final Long customerId) {
        return orderRepository.findByCustomerId(customerId).stream()
                .map(orderMapper::convertOrderToOrderView)
                .toList();
    }

    @Override
    public List<OrderView> getOrdersByRestaurantId(final Long restaurantId) {
        return orderRepository.findByRestaurantId(restaurantId).stream()
                .map(orderMapper::convertOrderToOrderView)
                .toList();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public OrderView updateOrderStatus(final int orderId, final OrderStatus newStatus) {
        if (newStatus == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order status is required");
        Order order = orderRepository.findById((long) orderId).orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order not found"
                        ));

        // Keep the original status to detect the transition to READY.
        OrderStatus previousStatus = order.getStatus();

        if (!previousStatus.canTransitionTo(newStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Illegal status change from " + previousStatus + " to " + newStatus);
        }

        order.setStatus(newStatus);
        Order savedOrder = orderRepository.save(order);

        // Publish only on the transition to READY for delivery orders.
        // The courier listener runs after commit, once the new status is durable.
        if (previousStatus != OrderStatus.READY && newStatus == OrderStatus.READY && savedOrder.getOrderType() == OrderType.DELIVERY) {
            eventPublisher.publishEvent(new OrderReadyEvent(
                    savedOrder.getId(),
                    savedOrder.getRestaurant().getAddress(),
                    savedOrder.getDeliveryAddress(),
                    savedOrder.getCustomer().getMobilePhoneNumber()
            ));
        }

        return orderMapper.convertOrderToOrderView(savedOrder);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public OrderView cancelOrder(final int orderId, final Long customerId) {
        Order order = orderRepository.findById((long) orderId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getCustomer().getId() == null || !order.getCustomer().getId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to cancel this order");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING orders can be cancelled");
        }

        order.setStatus(OrderStatus.CANCELLED);
        return orderMapper.convertOrderToOrderView(orderRepository.save(order));
    }

    @Override
    public void checkOrderOwnership(final int orderId, final Long ownerId) {
        Order order = orderRepository.findById((long) orderId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getRestaurant().getOwner() == null || !order.getRestaurant().getOwner().getId().equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
    }

    @Override
    public void checkRestaurantOwnership(final Long restaurantId, final Long ownerId) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Restaurant not found"));
        if (restaurant.getOwner() == null || !restaurant.getOwner().getId().equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Restaurant not found");
        }
    }

    /** {@inheritDoc} */
    @Override
    // The after-commit listener needs a new transaction to persist tracking data.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordCourierDispatch(final Long orderId, final String trackingId, final String courierStatus, final int estimatedMinutes) {

        Order order = orderRepository.findById(orderId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        order.setCourierTrackingId(trackingId);
        order.setCourierStatus(courierStatus);
        order.setCourierEstimatedMinutes(estimatedMinutes);

        if (order.getStatus() == OrderStatus.READY) {
            order.setStatus(OrderStatus.DISPATCH_PENDING);
        }

        orderRepository.save(order);
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public CourierDeliveryResponse getCourierDelivery(final int orderId) {
        Order order = orderRepository.findById((long) orderId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        if (order.getCourierTrackingId() == null || order.getCourierTrackingId().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No courier delivery exists for this order"
            );
        }

        CourierDeliveryResponse response = courierPort.getDeliveryStatus(order.getCourierTrackingId());

        // Reject mismatched responses before updating the local order.
        if (response == null || !order.getId().equals(response.orderId()) || !order.getCourierTrackingId().equals(response.trackingId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Courier returned data that does not match the order"
            );
        }

        order.setCourierStatus(response.status());
        order.setCourierEstimatedMinutes(response.estimatedMinutes());

        // A delivered response may arrive before the intermediate status was observed.
        if ("IN_TRANSIT".equals(response.status()) && order.getStatus() == OrderStatus.DISPATCH_PENDING) {
            order.setStatus(OrderStatus.OUT_FOR_DELIVERY);
        } else if ("DELIVERED".equals(response.status())) {
            if (order.getStatus() == OrderStatus.DISPATCH_PENDING) {
                order.setStatus(OrderStatus.OUT_FOR_DELIVERY);
            }
            if (order.getStatus() == OrderStatus.OUT_FOR_DELIVERY) {
                order.setStatus(OrderStatus.DELIVERED);
            }
        }

        orderRepository.save(order);
        return response;
    }

    @Override
    public void checkCustomerOrderOwnership(final int orderId, final Long customerId) {
        Order order = orderRepository.findById((long) orderId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        if (!order.getCustomer().getId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public void applyCourierCallback(final CourierDeliveryResponse response) {
        if (response == null || response.orderId() == null || response.trackingId() == null || !"DELIVERED".equals(response.status())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Courier callback"
            );
        }

        Order order = orderRepository.findById(response.orderId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        // The tracking ID must belong to this order before any state is changed.
        if (order.getCourierTrackingId() == null || !order.getCourierTrackingId().equals(response.trackingId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Courier tracking ID does not match the order"
            );
        }

        order.setCourierStatus(response.status());
        order.setCourierEstimatedMinutes(response.estimatedMinutes());

        if (order.getStatus() == OrderStatus.DISPATCH_PENDING) {
            order.setStatus(OrderStatus.OUT_FOR_DELIVERY);
        }

        if (order.getStatus() == OrderStatus.OUT_FOR_DELIVERY) {
            order.setStatus(OrderStatus.DELIVERED);
        }

        // Repeated DELIVERED callbacks are accepted without a further transition.
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order cannot be marked delivered from its current status"
            );
        }

        orderRepository.save(order);
    }

}
