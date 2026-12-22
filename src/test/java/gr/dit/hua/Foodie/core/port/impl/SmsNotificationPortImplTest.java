package gr.dit.hua.Foodie.core.port.impl;

import gr.dit.hua.Foodie.core.port.dto.SendSmsRequest;
import gr.dit.hua.Foodie.core.port.dto.SendSmsResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Import the project classes:
// SmsNotificationPortImpl, SendSmsRequest, SendSmsResult

@ExtendWith(MockitoExtension.class)
class SmsNotificationPortImplTest {

    private static final String BASE_URL = "http://localhost:8081";
    private static final String API_TOKEN = "test-api-token";
    private static final String PHONE = "+306900000001";
    private static final String CONTENT = "Your Foodie order has been accepted.";
    private static final String REQUEST_ID = "request-123";

    @Mock
    private RestTemplate restTemplate;

    private SmsNotificationPortImpl smsNotificationPort;

    @BeforeEach
    void setUp() {
        smsNotificationPort = new SmsNotificationPortImpl(restTemplate, BASE_URL, API_TOKEN);
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        // Prevents the MDC request ID from leaking into other tests.
        MDC.clear();
    }

    @Test
    void sendSmsReturnsTrueWhenNocAcceptsSms() {
        // A successful NOC response with sent=true means the SMS was accepted.
        when(restTemplate.postForEntity(
                eq(BASE_URL + "/api/v1/sms"),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(true)));

        boolean result = smsNotificationPort.sendSms(PHONE, CONTENT);

        assertTrue(result);
    }

    @Test
    void sendSmsReturnsFalseWhenNocDoesNotSendSms() {
        // The NOC may successfully process the request but report that the SMS was not sent.
        when(restTemplate.postForEntity(
                eq(BASE_URL + "/api/v1/sms"),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(false)));

        boolean result = smsNotificationPort.sendSms(PHONE, CONTENT);

        assertFalse(result);
    }

    @Test
    void sendSmsSendsCorrectRequestPayload() {
        // The external NOC must receive the exact recipient and message content.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(true)));

        smsNotificationPort.sendSms(PHONE, CONTENT);

        ArgumentCaptor<HttpEntity<SendSmsRequest>> captor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).postForEntity(
                eq(BASE_URL + "/api/v1/sms"),
                captor.capture(),
                eq(SendSmsResult.class)
        );

        SendSmsRequest request = captor.getValue().getBody();

        assertNotNull(request);
        assertEquals(PHONE, request.e164());
        assertEquals(CONTENT, request.content());
        assertEquals(MediaType.APPLICATION_JSON,
                captor.getValue().getHeaders().getContentType());
    }

    @Test
    void sendSmsUsesBearerTokenWhenConfigured() {
        // When an API token is configured, the request must authenticate with Bearer authentication.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(true)));

        smsNotificationPort.sendSms(PHONE, CONTENT);

        ArgumentCaptor<HttpEntity<SendSmsRequest>> captor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).postForEntity(
                anyString(),
                captor.capture(),
                eq(SendSmsResult.class)
        );

        assertEquals("Bearer " + API_TOKEN,
                captor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void sendSmsPropagatesRequestId() {
        // The correlation ID must be forwarded so the NOC can trace the same request.
        MDC.put("requestId", REQUEST_ID);

        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(true)));

        smsNotificationPort.sendSms(PHONE, CONTENT);

        ArgumentCaptor<HttpEntity<SendSmsRequest>> captor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).postForEntity(
                anyString(),
                captor.capture(),
                eq(SendSmsResult.class)
        );

        assertEquals(REQUEST_ID,
                captor.getValue().getHeaders().getFirst("X-Request-ID"));
    }

    @Test
    void sendSmsDoesNotAddRequestIdWhenMissing() {
        // Without a correlation ID in MDC, the optional header must not be added.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(true)));

        smsNotificationPort.sendSms(PHONE, CONTENT);

        ArgumentCaptor<HttpEntity<SendSmsRequest>> captor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).postForEntity(
                anyString(),
                captor.capture(),
                eq(SendSmsResult.class)
        );

        assertNull(captor.getValue().getHeaders().getFirst("X-Request-ID"));    }

    @Test
    void sendSmsDoesNotAddAuthorizationWhenTokenIsBlank() {
        // Authentication must be omitted when no API token is configured.
        SmsNotificationPortImpl portWithoutToken =
                new SmsNotificationPortImpl(restTemplate, BASE_URL, " ");

        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(new SendSmsResult(true)));

        portWithoutToken.sendSms(PHONE, CONTENT);

        ArgumentCaptor<HttpEntity<SendSmsRequest>> captor =
                ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).postForEntity(
                anyString(),
                captor.capture(),
                eq(SendSmsResult.class)
        );

        assertNull(captor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void sendSmsRejectsNullPhoneNumber() {
        // A recipient phone number is mandatory.
        assertThrows(NullPointerException.class,
                () -> smsNotificationPort.sendSms(null, CONTENT));

        verifyNoInteractions(restTemplate);
    }

    @Test
    void sendSmsRejectsBlankPhoneNumber() {
        // A blank recipient phone number is invalid.
        assertThrows(IllegalArgumentException.class,
                () -> smsNotificationPort.sendSms(" ", CONTENT));

        verifyNoInteractions(restTemplate);
    }

    @Test
    void sendSmsRejectsNullContent() {
        // SMS content cannot be null.
        assertThrows(NullPointerException.class,
                () -> smsNotificationPort.sendSms(PHONE, null));

        verifyNoInteractions(restTemplate);
    }

    @Test
    void sendSmsRejectsBlankContent() {
        // SMS content must contain at least one non-whitespace character.
        assertThrows(IllegalArgumentException.class,
                () -> smsNotificationPort.sendSms(PHONE, " "));

        verifyNoInteractions(restTemplate);
    }

    @Test
    void sendSmsThrowsWhenNocRejectsRequest() {
        // HTTP 4xx indicates that the NOC rejected the SMS request.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenThrow(new HttpClientErrorException(HttpStatus.BAD_REQUEST));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> smsNotificationPort.sendSms(PHONE, CONTENT)
        );

        assertTrue(exception.getMessage().contains("NOC rejected SMS request"));
    }

    @Test
    void sendSmsThrowsWhenCommunicationFails() {
        // Communication failures must be exposed as an IllegalStateException.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenThrow(new ResourceAccessException("Connection timed out"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> smsNotificationPort.sendSms(PHONE, CONTENT)
        );

        assertTrue(exception.getMessage().contains("NOC SMS timeout or service error"));
    }

    @Test
    void sendSmsThrowsWhenResponseBodyIsNull() {
        // A successful HTTP status without a response body is still an invalid NOC response.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.ok(null));

        assertThrows(IllegalStateException.class,
                () -> smsNotificationPort.sendSms(PHONE, CONTENT));
    }

    @Test
    void sendSmsThrowsWhenResponseIsNotSuccessful() {
        // A non-2xx response must not be treated as a successful SMS operation.
        when(restTemplate.postForEntity(
                anyString(),
                any(HttpEntity.class),
                eq(SendSmsResult.class)
        )).thenReturn(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new SendSmsResult(true)));

        assertThrows(IllegalStateException.class,
                () -> smsNotificationPort.sendSms(PHONE, CONTENT));
    }
}