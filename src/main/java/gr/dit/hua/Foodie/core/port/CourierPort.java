package gr.dit.hua.Foodie.core.port;

import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;

/**
 * Defines the application boundary for courier delivery operations.
 */
public interface CourierPort {

    /** Creates a courier delivery and returns its tracking details and estimate. */
    CourierDeliveryResponse requestDelivery(CourierDeliveryRequest request);

    /** Retrieves the latest courier delivery details by tracking ID. */
    CourierDeliveryResponse getDeliveryStatus(String trackingId);
}
