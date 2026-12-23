package gr.dit.hua.Foodie.core.port.impl;

import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailNotificationPortImplTest {

    @Mock
    private JavaMailSender mailSender;

    private EmailNotificationPortImpl emailNotificationPort;

    private MimeMessage mimeMessage;

    private static final String FROM_ADDRESS = "foodie@test.com";
    private static final String SENDER_NAME = "Foodie";
    private static final String TO = "customer@test.com";
    private static final String SUBJECT = "Welcome to Foodie";
    private static final String BODY = "Your account was successfully created.";

    @BeforeEach
    void setUp() {
        mimeMessage = new MimeMessage((Session) null);

        emailNotificationPort = new EmailNotificationPortImpl(
                mailSender,
                FROM_ADDRESS,
                SENDER_NAME
        );

        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
    }

    // Finds the HTML content recursively inside nested MIME multiparts.
    private String findHtmlContent(Part part) throws Exception {
        if (part.isMimeType("text/html")) {
            return part.getContent().toString();
        }

        Object content = part.getContent();

        if (content instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String html = findHtmlContent(multipart.getBodyPart(i));
                if (html != null) return html;
            }
        }

        return null;
    }

    // Checks whether the inline logo exists inside nested MIME multiparts.
    private boolean containsInlineLogo(Part part) throws Exception {
        String[] contentIds = part.getHeader("Content-ID");

        if (contentIds != null) {
            for (String contentId : contentIds) {
                if (contentId.contains("foodieLogo")) return true;
            }
        }

        Object content = part.getContent();

        if (content instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                if (containsInlineLogo(multipart.getBodyPart(i))) return true;
            }
        }

        return false;
    }

    // Rule 1: a valid email must be created and sent successfully.

    /**
     * A valid email is passed to the configured mail sender.
     *
     * The mail sender is mocked to avoid sending real email during the test.
     */
    @Test
    void sendEmailSendsMessageSuccessfully() throws Exception {
        emailNotificationPort.sendEmail(TO, SUBJECT, BODY);

        verify(mailSender).send(mimeMessage);

        assertEquals(TO, mimeMessage.getAllRecipients()[0].toString());
        assertEquals(SUBJECT, mimeMessage.getSubject());
        assertEquals(FROM_ADDRESS, mimeMessage.getFrom()[0].toString()
                .substring(mimeMessage.getFrom()[0].toString().indexOf('<') + 1,
                        mimeMessage.getFrom()[0].toString().indexOf('>')));
    }

    // Rule 2: HTML special characters must be escaped.

    /**
     * User-controlled HTML characters are escaped before the message is rendered.
     *
     * The mail sender is mocked to avoid sending real email during the test.
     */
    @Test
    void sendEmailEscapesHtmlCharacters() throws Exception {
        String body = "Foodie & <Restaurant> > Customer";

        emailNotificationPort.sendEmail(TO, SUBJECT, body);

        mimeMessage.saveChanges();

        String html = findHtmlContent(mimeMessage);

        assertNotNull(html);
        assertTrue(html.contains("Foodie &amp; &lt;Restaurant&gt; &gt; Customer"));
    }

    // Rule 3: newlines must be converted into HTML line breaks.

    /**
     * Line breaks in the message are preserved in the HTML email.
     *
     * The mail sender is mocked to avoid sending real email during the test.
     */
    @Test
    void sendEmailConvertsNewlinesToHtmlBreaks() throws Exception {
        String body = "First line\nSecond line";

        emailNotificationPort.sendEmail(TO, SUBJECT, body);

        mimeMessage.saveChanges();

        String html = findHtmlContent(mimeMessage);

        assertNotNull(html);
        assertTrue(html.contains("First line<br>Second line"));
    }

    // Rule 4: the Foodie logo must be attached inline.

    /**
     * The message includes the inline logo expected by the email template.
     *
     * The mail sender is mocked to avoid sending real email during the test.
     */
    @Test
    void sendEmailIncludesInlineLogo() throws Exception {
        emailNotificationPort.sendEmail(TO, SUBJECT, BODY);

        assertTrue(containsInlineLogo(mimeMessage));
    }

    // Rule 5: a messaging error must be converted into MailSendException.

    /**
     * A message creation error is exposed as a mail sending failure.
     *
     * The mail sender is mocked to avoid sending real email during the test.
     */
    @Test
    void sendEmailThrowsMailSendExceptionWhenMessageCannotBeCreated() {
        when(mailSender.createMimeMessage()).thenThrow(new MailSendException("Mail server error"));

        assertThrows(
                MailSendException.class,
                () -> emailNotificationPort.sendEmail(TO, SUBJECT, BODY)
        );
    }
}