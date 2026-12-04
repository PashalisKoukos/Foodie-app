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

import java.util.Objects;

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
     * Creates the courier delivery, stores the POST response, then fetches and
     * stores the latest courier estimate using GET.
     *
     * @param event details of the order that became ready
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void requestCourier(final OrderReadyEvent event) {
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

        // Save the POST response first, so the tracking ID and initial estimate
        // are not lost if the following GET fails.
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

        // GET: fetch the latest status and estimated delivery time.
        final CourierDeliveryResponse latest;

        try {
            latest = courierPort.getDeliveryStatus(created.trackingId());
        } catch (RuntimeException exception) {
            LOGGER.warn(
                    "Could not refresh courier estimate for order {}. Keeping the estimate from POST.",
                    event.orderId(),
                    exception
            );
            return;
        }

        if (latest == null || !Objects.equals(created.trackingId(), latest.trackingId()) || !Objects.equals(event.orderId(), latest.orderId())) {
            LOGGER.warn(
                    "Courier GET returned data that does not match order {}. Keeping the estimate from POST.",
                    event.orderId()
            );
            return;
        }

        // Save the latest values returned by GET.
        orderService.recordCourierDispatch(
                event.orderId(),
                latest.trackingId(),
                latest.status(),
                latest.estimatedMinutes()
        );
        LOGGER.info(
                "Courier status refreshed for order {} with status={} estimatedMinutes={}",
                event.orderId(),
                latest.status(),
                latest.estimatedMinutes()
        );
    }
}
