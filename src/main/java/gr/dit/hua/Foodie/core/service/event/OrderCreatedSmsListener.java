package gr.dit.hua.Foodie.core.service.event;

import gr.dit.hua.Foodie.core.port.SmsNotificationPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Sends an order confirmation SMS only after the order transaction commits.
 */
@Component
public class OrderCreatedSmsListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrderCreatedSmsListener.class);
    private final SmsNotificationPort smsNotificationPort;

    public OrderCreatedSmsListener(final SmsNotificationPort smsNotificationPort) {this.smsNotificationPort = smsNotificationPort;}

    /**
     * Sends a confirmation SMS after a successful order commit. Missing phone
     * numbers and delivery failures are logged without changing the order result.
     *
     * @param event committed order details used to build the confirmation message
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendConfirmation(final OrderCreatedEvent event) {
        if (event.customerPhone() == null || event.customerPhone().isBlank()) {
            LOGGER.warn("Order confirmation SMS skipped because order {} has no customer phone number.", event.orderId());
            return;
        }

        String amount = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("el-GR")).format(event.totalPrice());
        String message = "Ευχαριστούμε για την παραγγελία σας από το "
                + event.restaurantName()
                + ". Το ποσό της χρέωσης είναι "
                + amount
                + ".";

        try {
            boolean sent = smsNotificationPort.sendSms(event.customerPhone(), message);
            if (!sent) LOGGER.warn("Order confirmation SMS was not sent for order {}.", event.orderId());

        } catch (Exception exception) {
            LOGGER.warn("Order confirmation SMS delivery failed for order {}. The order remains successful.", event.orderId(), exception);
        }
    }
}
