package gr.dit.hua.Foodie.core.service.event;

import gr.dit.hua.Foodie.core.port.CourierPort;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Requests a courier after a delivery order has been committed as ready.
 */
@Component
public class OrderReadyCourierListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrderReadyCourierListener.class);
    private final CourierPort courierPort;
    private final OrderService orderService;
    private final String callbackUrl;

    public OrderReadyCourierListener(final CourierPort courierPort, final OrderService orderService, @Value("${foodie.courier.callback-url}") final String callbackUrl) {
        this.courierPort = courierPort;
        this.orderService = orderService;
        this.callbackUrl = callbackUrl;
    }

    /**
     * Creates the courier delivery and stores its initial tracking information.
     * Later updates can be requested through the delivery endpoint.
     *
     * @param event details of the order that became ready
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void requestCourier(final OrderReadyEvent event) {
        // A stable key lets repeated attempts refer to the same courier delivery.
        String idempotencyKey = "foodie-order-" + event.orderId();

        CourierDeliveryRequest request = new CourierDeliveryRequest(
                idempotencyKey,
                event.orderId(),
                event.pickupAddress(),
                event.deliveryAddress(),
                event.customerPhone(),
                callbackUrl
        );

        // POST: create the delivery.
        CourierDeliveryResponse created = courierPort.requestDelivery(request);

        // Store the initial tracking ID and estimate from the POST response.
        orderService.recordCourierDispatch(
                event.orderId(),
                created.trackingId(),
                created.status(),
                created.estimatedMinutes()
        );
        LOGGER.info(
                "Courier delivery created for order {} with trackingId={} estimatedMinutes={}",
                event.orderId(),
                created.trackingId(),
                created.estimatedMinutes()
        );

    }
}
