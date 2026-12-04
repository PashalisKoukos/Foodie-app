package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.service.OrderService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/api/v1/courier")
public class CourierCallbackResource {

    private final OrderService orderService;
    private final String callbackToken;

    public CourierCallbackResource(
            final OrderService orderService,
            @Value("${foodie.courier.callback-token}") final String callbackToken) {
        this.orderService = orderService;
        this.callbackToken = callbackToken;
    }

    @PostMapping("/callback")
    public ResponseEntity<Void> receiveCallback(
            @RequestHeader(
                    value = "X-Courier-Callback-Token",
                    required = false
            ) final String receivedToken,
            @RequestBody final CourierDeliveryResponse response) {

        if (receivedToken == null
                || !MessageDigest.isEqual(
                callbackToken.getBytes(StandardCharsets.UTF_8),
                receivedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid Courier callback token"
            );
        }

        orderService.applyCourierCallback(response);
        return ResponseEntity.noContent().build();
    }
}

