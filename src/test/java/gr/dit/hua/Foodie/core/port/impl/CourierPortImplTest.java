package gr.dit.hua.Foodie.core.port.impl;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourierPortImplTest {

    @Mock
    private RestTemplate restTemplate;

    private CourierPortImpl courierPort;

    private static final String BASE_URL = "http://localhost:8082/";
    private static final String USERNAME = "courier";
    private static final String PASSWORD = "courier123";
    private static final String DELIVERY_URL = "http://localhost:8082/api/v1/deliveries";
    private static final String TRACKING_ID = "TRK-123456";

    // Creates a sample delivery request.
    private CourierDeliveryRequest deliveryRequest() {
        return new CourierDeliveryRequest(
                "order-1",
                1L,
                "Restaurant Street 1",
                "Customer Street 2",
                "+306900000001",
                "http://localhost:8080/api/v1/courier/callback"
        );
    }

    // Creates a sample courier response.
    private CourierDeliveryResponse deliveryResponse() {
        return new CourierDeliveryResponse(
                TRACKING_ID,
                1L,
                "PENDING",
                35
        );
    }

    @BeforeEach
    void setUp() {
        courierPort = new CourierPortImpl(
                restTemplate,
                BASE_URL,
                USERNAME,
                PASSWORD
        );
    }

    // Rule 1: a valid delivery request must return the courier response.

    @Test
    void requestDeliveryReturnsResponseSuccessfully() {
        CourierDeliveryRequest request = deliveryRequest();
        CourierDeliveryResponse response = deliveryResponse();

        when(restTemplate.exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        )).thenReturn(ResponseEntity.ok(response));

        CourierDeliveryResponse result = courierPort.requestDelivery(request);

        assertEquals(response, result);
        assertEquals(TRACKING_ID, result.trackingId());
        assertEquals(1L, result.orderId());
        assertEquals("PENDING", result.status());
        assertEquals(35, result.estimatedMinutes());

        verify(restTemplate).exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        );
    }

    // Rule 2: the delivery request must contain Basic Authentication.

    @Test
    void requestDeliveryUsesBasicAuthentication() {
        CourierDeliveryRequest request = deliveryRequest();

        when(restTemplate.exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        )).thenReturn(ResponseEntity.ok(deliveryResponse()));

        courierPort.requestDelivery(request);

        ArgumentCaptor<HttpEntity> captor = ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                captor.capture(),
                eq(CourierDeliveryResponse.class)
        );

        String expectedAuth = "Basic " + Base64.getEncoder()
                .encodeToString((USERNAME + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));

        assertEquals(expectedAuth, captor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        assertEquals(request, captor.getValue().getBody());
    }

    // Rule 3: an empty courier response must result in an exception.

    @Test
    void requestDeliveryThrowsWhenResponseBodyIsEmpty() {
        when(restTemplate.exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        )).thenReturn(ResponseEntity.<CourierDeliveryResponse>ok().build());

        assertThrows(
                IllegalStateException.class,
                () -> courierPort.requestDelivery(deliveryRequest())
        );
    }

    // Rule 4: a timeout must trigger a retry and eventually return the response.

    @Test
    void requestDeliveryRetriesAfterTimeout() {
        CourierDeliveryRequest request = deliveryRequest();
        CourierDeliveryResponse response = deliveryResponse();

        ResourceAccessException timeout = new ResourceAccessException(
                "Request timed out",
                new SocketTimeoutException()
        );

        when(restTemplate.exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        )).thenThrow(timeout).thenReturn(ResponseEntity.ok(response));

        CourierDeliveryResponse result = courierPort.requestDelivery(request);

        assertEquals(response, result);

        verify(restTemplate, times(2)).exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        );
    }

    // Rule 5: delivery creation must stop after three failed timeout attempts.

    @Test
    void requestDeliveryStopsAfterThreeTimeoutAttempts() {
        ResourceAccessException timeout = new ResourceAccessException(
                "Request timed out",
                new SocketTimeoutException()
        );

        when(restTemplate.exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        )).thenThrow(timeout);

        assertThrows(
                ResourceAccessException.class,
                () -> courierPort.requestDelivery(deliveryRequest())
        );

        verify(restTemplate, times(3)).exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        );
    }

    // Rule 6: a non-timeout connection error must not trigger retries.

    @Test
    void requestDeliveryDoesNotRetryForNonTimeoutException() {
        ResourceAccessException exception = new ResourceAccessException("Connection refused");

        when(restTemplate.exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        )).thenThrow(exception);

        assertThrows(
                ResourceAccessException.class,
                () -> courierPort.requestDelivery(deliveryRequest())
        );

        verify(restTemplate, times(1)).exchange(
                eq(DELIVERY_URL),
                eq(HttpMethod.POST),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class)
        );
    }

    // Rule 7: delivery status must be retrieved using GET and Basic Authentication.

    @Test
    void getDeliveryStatusReturnsResponseSuccessfully() {
        CourierDeliveryResponse response = deliveryResponse();

        when(restTemplate.exchange(
                eq(DELIVERY_URL + "/{trackingId}"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class),
                eq(TRACKING_ID)
        )).thenReturn(ResponseEntity.ok(response));

        CourierDeliveryResponse result = courierPort.getDeliveryStatus(TRACKING_ID);

        assertEquals(response, result);
        assertEquals(TRACKING_ID, result.trackingId());
        assertEquals("PENDING", result.status());

        ArgumentCaptor<HttpEntity> captor = ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).exchange(
                eq(DELIVERY_URL + "/{trackingId}"),
                eq(HttpMethod.GET),
                captor.capture(),
                eq(CourierDeliveryResponse.class),
                eq(TRACKING_ID)
        );

        assertEquals(
                "Basic " + Base64.getEncoder().encodeToString(
                        (USERNAME + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8)
                ),
                captor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION)
        );
    }

    // Rule 8: an empty status response must result in an exception.

    @Test
    void getDeliveryStatusThrowsWhenResponseBodyIsEmpty() {
        when(restTemplate.exchange(
                eq(DELIVERY_URL + "/{trackingId}"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(CourierDeliveryResponse.class),
                eq(TRACKING_ID)
        )).thenReturn(ResponseEntity.<CourierDeliveryResponse>ok().build());

        assertThrows(
                IllegalStateException.class,
                () -> courierPort.getDeliveryStatus(TRACKING_ID)
        );
    }
}
