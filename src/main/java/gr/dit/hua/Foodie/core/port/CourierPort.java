package gr.dit.hua.Foodie.core.port;

import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;

public interface CourierPort {

    CourierDeliveryResponse requestDelivery(CourierDeliveryRequest request);

    CourierDeliveryResponse getDeliveryStatus(String trackingId);
}
