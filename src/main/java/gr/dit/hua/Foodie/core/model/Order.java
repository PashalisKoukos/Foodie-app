package gr.dit.hua.Foodie.core.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a customer order and its courier tracking information.
 */
@Entity
@Table(name = "foodie_order")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "courier_tracking_id", unique = true, length = 64)
    private String courierTrackingId;

    @Column(name = "courier_status", length = 32)
    private String courierStatus;

    @Column(name = "courier_estimated_minutes")
    private Integer courierEstimatedMinutes;

    @ManyToOne(fetch = FetchType.LAZY) // One customer can exist in multiple orders
    @JoinColumn(name = "customer_id", nullable = false)
    @NotNull
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY) // One restaurant can exist in multiple orders
    @JoinColumn(name = "restaurant_id", nullable = false)
    @NotNull
    private Restaurant restaurant;

    // Saving the order also saves its items, in the same transaction
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Column(name = "total_price", nullable = false, precision = 10, scale = 2)
    @NotNull
    private BigDecimal totalPrice;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @NotNull
    private OrderStatus status;

    @Column(name = "delivery_address", length = 255)
    private String deliveryAddress;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false)
    private OrderType orderType;

    public Order() {
    }

    public Order(User customer, Restaurant restaurant, List<OrderItem> items,
                 BigDecimal totalPrice, OrderStatus status, String deliveryAddress, OrderType orderType) {
        this.customer = customer;
        this.restaurant = restaurant;
        this.totalPrice = totalPrice;
        this.status = status;
        this.deliveryAddress = deliveryAddress;
        this.orderType = orderType;
        if (items != null) {
            items.forEach(this::addItem);
        }
    }

    /**
     * Adds an item and sets the owning side of the JPA relationship.
     *
     * @param item item to associate with this order
     */
    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getCustomer() {
        return customer;
    }

    public void setCustomer(User customer) {
        this.customer = customer;
    }

    public Restaurant getRestaurant() {
        return restaurant;
    }

    public void setRestaurant(Restaurant restaurant) {
        this.restaurant = restaurant;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items.clear();
        if (items != null) {
            items.forEach(this::addItem);
        }
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public OrderType getOrderType() {
        return orderType;
    }

    public void setOrderType(OrderType orderType) {
        this.orderType = orderType;
    }


    public String getCourierTrackingId() {
        return courierTrackingId;
    }

    public void setCourierTrackingId(String courierTrackingId) {
        this.courierTrackingId = courierTrackingId;
    }

    public String getCourierStatus() {
        return courierStatus;
    }

    public void setCourierStatus(String courierStatus) {
        this.courierStatus = courierStatus;
    }

    public Integer getCourierEstimatedMinutes() {
        return courierEstimatedMinutes;
    }

    public void setCourierEstimatedMinutes(Integer courierEstimatedMinutes) {
        this.courierEstimatedMinutes = courierEstimatedMinutes;
    }
}
