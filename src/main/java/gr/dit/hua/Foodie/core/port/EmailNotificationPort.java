package gr.dit.hua.Foodie.core.port;

/**
 * Defines the application boundary for email notifications.
 */
public interface EmailNotificationPort {
    /** Sends a plain-text email to the specified recipient. */
    void sendEmail(String to, String subject, String body);
}
