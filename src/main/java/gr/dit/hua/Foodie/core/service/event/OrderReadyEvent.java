package gr.dit.hua.Foodie.core.service.event;

/**
 * Event raised after a delivery order transitions to READY.
 *
 * @param orderId ID of the ready Foodie order
 * @param pickupAddress restaurant address used as the courier pickup location
 * @param deliveryAddress customer delivery address
 * @param customerPhone customer phone number passed to the courier service
 */
public record OrderReadyEvent(
        Long orderId,
        String pickupAddress,
        String deliveryAddress,
        String customerPhone
) {}
