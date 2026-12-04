package gr.dit.hua.Foodie.core.service.event;

import gr.dit.hua.Foodie.core.port.CourierPort;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.service.OrderService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrderReadyCourierListener {

    private final CourierPort courierPort;
    private final OrderService orderService;
    private final String callbackUrl;

    public OrderReadyCourierListener(
            CourierPort courierPort,
            OrderService orderService,
            @Value("${foodie.courier.callback-url}") String callbackUrl) {
        this.courierPort = courierPort;
        this.orderService = orderService;
        this.callbackUrl = callbackUrl;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void requestCourier(OrderReadyEvent event) {
        String idempotencyKey = "foodie-order-" + event.orderId();

        CourierDeliveryRequest request = new CourierDeliveryRequest(
                idempotencyKey,
                event.orderId(),
                event.pickupAddress(),
                event.deliveryAddress(),
                event.customerPhone(),
                callbackUrl
        );

        CourierDeliveryResponse response = courierPort.requestDelivery(request);

        orderService.recordCourierDispatch(
                event.orderId(),
                response.trackingId(),
                response.status(),
                response.estimatedMinutes()
        );
    }
}

