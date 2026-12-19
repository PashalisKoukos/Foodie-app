package gr.dit.hua.Foodie.core.port.impl;

import gr.dit.hua.Foodie.core.port.CourierPort;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;

/**
 * Implements courier operations by calling the external courier API.
 */
@Service
public class CourierPortImpl implements CourierPort {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String username;
    private final String password;

    public CourierPortImpl(
            @Qualifier("restTemplate") RestTemplate restTemplate,
            @Value("${foodie.courier.base-url}") String baseUrl,
            @Value("${foodie.courier.username}") String username,
            @Value("${foodie.courier.password}") String password) {

        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.username = username;
        this.password = password;
    }

    /**
     * Requests a delivery, retrying timeouts up to three total attempts.
     * Each attempt uses the same request and idempotency key.
     *
     * @param request delivery creation request
     * @return the courier response
     */
    @Override
    public CourierDeliveryResponse requestDelivery(CourierDeliveryRequest request) {
        final int maxAttempts = 3;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return sendDeliveryRequest(request);
            } catch (ResourceAccessException exception) {
                if (!isTimeout(exception) || attempt == maxAttempts) {
                    throw exception;
                }

                try {
                    Thread.sleep(200L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(
                            "Courier retry interrupted", interrupted
                    );
                }
            }
        }

        throw new IllegalStateException("Courier request failed");
    }

    /**
     * Sends one delivery creation request.
     *
     * @param request delivery creation request
     * @return the created or existing delivery
     */
    private CourierDeliveryResponse sendDeliveryRequest(CourierDeliveryRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(username, password);

        HttpEntity<CourierDeliveryRequest> entity = new HttpEntity<>(request, headers);

        ResponseEntity<CourierDeliveryResponse> response =
                restTemplate.exchange(
                        baseUrl + "/api/v1/deliveries",
                        HttpMethod.POST,
                        entity,
                        CourierDeliveryResponse.class
                );

        if (response.getBody() == null) {
            throw new IllegalStateException("Courier returned an empty response");
        }

        return response.getBody();
    }

    /**
     * Checks whether the exception chain contains a socket timeout.
     *
     * @param exception exception raised by the HTTP client
     * @return true if a socket timeout occurred
     */
    private boolean isTimeout(Throwable exception) {
        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof SocketTimeoutException) {
                return true;
            }
            cause = cause.getCause();
        }

        return false;
    }

    /**
     * Retrieves the current delivery status and estimate.
     *
     * @param trackingId courier tracking identifier
     * @return current delivery information
     */
    @Override
    public CourierDeliveryResponse getDeliveryStatus(String trackingId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(username, password);

        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<CourierDeliveryResponse> response =
                restTemplate.exchange(
                        baseUrl + "/api/v1/deliveries/{trackingId}",
                        HttpMethod.GET,
                        entity,
                        CourierDeliveryResponse.class,
                        trackingId
                );

        if (response.getBody() == null) {
            throw new IllegalStateException("Courier returned an empty response");
        }

        return response.getBody();
    }
}