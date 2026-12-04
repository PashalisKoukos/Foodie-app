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
import org.springframework.web.client.RestTemplate;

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

    @Override
    public CourierDeliveryResponse requestDelivery(CourierDeliveryRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(username, password);

        HttpEntity<CourierDeliveryRequest> entity =
                new HttpEntity<>(request, headers);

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
