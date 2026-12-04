package gr.dit.hua.Foodie.core.port;
/**
 * Port to external service for managing SMS notifications.
 */
public interface SmsNotificationPort {

    /** Sends SMS content to a recipient using an E.164 phone number. */
    boolean sendSms(final String e164, final String content);
}
