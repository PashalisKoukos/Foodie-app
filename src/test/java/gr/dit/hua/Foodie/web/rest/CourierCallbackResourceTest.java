package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryResponse;
import gr.dit.hua.Foodie.core.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Verifies callback authentication and delegation without contacting a courier.
 */
@ExtendWith(MockitoExtension.class)
class CourierCallbackResourceTest {

    @Mock
    private OrderService orderService;

    private CourierCallbackResource resource;
    private final CourierDeliveryResponse delivery =
            new CourierDeliveryResponse("TRK-123", 1L, "IN_TRANSIT", 20);

    @BeforeEach
    void setUp() {
        resource = new CourierCallbackResource(orderService, "test-token");
    }

    /** A valid shared token allows the update to reach the order service. */
    @Test
    void validTokenAppliesUpdate() {
        assertEquals(HttpStatus.NO_CONTENT,
                resource.receiveCallback("test-token", delivery).getStatusCode());
        verify(orderService).applyCourierCallback(delivery);
    }

    /** A missing token must not invoke the order service. */
    @Test
    void missingTokenRejectsUpdate() {
        assertUnauthorized(null);
    }

    /** An incorrect token must be rejected before applying the update. */
    @Test
    void invalidTokenRejectsUpdate() {
        assertUnauthorized("incorrect-token");
    }

    /** Checks both the HTTP error and the absence of service interactions. */
    private void assertUnauthorized(String token) {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> resource.receiveCallback(token, delivery));
        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verifyNoInteractions(orderService);
    }
}
