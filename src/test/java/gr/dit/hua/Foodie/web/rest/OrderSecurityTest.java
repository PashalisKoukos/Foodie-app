package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.config.JsonConfig;
import gr.dit.hua.Foodie.config.SecurityConfig;
import gr.dit.hua.Foodie.core.model.Role;
import gr.dit.hua.Foodie.core.model.User;
import gr.dit.hua.Foodie.core.repository.UserRepository;
import gr.dit.hua.Foodie.core.security.AuthSuccessHandler;
import gr.dit.hua.Foodie.core.security.CurrentUserProvider;
import gr.dit.hua.Foodie.core.security.JwtAuthenticationFilter;
import gr.dit.hua.Foodie.core.security.JwtService;
import gr.dit.hua.Foodie.core.service.OrderService;
import gr.dit.hua.Foodie.web.rest.error.RestApiAccessDeniedHandler;
import gr.dit.hua.Foodie.web.rest.error.RestApiAuthenticationEntryPoint;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises the real JWT filter, security chains and order controller through
 * Spring MVC. Only persistence and business services are mocked, so these tests
 * need neither a database nor external services.
 */
@WebMvcTest(controllers = OrderResource.class, properties = {
        "app.jwt.secret=test-only-signing-key-with-at-least-32-bytes",
        "app.jwt.issuer=test-foodie",
        "app.jwt.audience=test-api",
        "app.jwt.ttl-minutes=60"
})
@Import({SecurityConfig.class, JsonConfig.class, AuthSuccessHandler.class, CurrentUserProvider.class,
        JwtService.class, JwtAuthenticationFilter.class,
        RestApiAuthenticationEntryPoint.class, RestApiAccessDeniedHandler.class})
class OrderSecurityTest {

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwt;
    @MockitoBean private UserRepository users;
    @MockitoBean private OrderService orders;

    /**
     * A protected endpoint must reject an anonymous caller before reaching the
     * order service. This verifies the actual API security chain.
     */
    @Test
    void missingTokenReturnsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/orders/customer/1"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(orders);
    }

    /**
     * A malformed bearer token must not establish an authenticated principal.
     */
    @Test
    void invalidTokenReturnsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/orders/customer/1")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(orders);
    }

    /**
     * A customer with a valid signed token can read their own order list.
     */
    @Test
    void customerCanReadOwnOrders() throws Exception {
        String token = userToken(1L, Role.CUSTOMER);
        when(orders.getOrdersByCustomerId(1L)).thenReturn(List.of());
        mvc.perform(get("/api/v1/orders/customer/1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        verify(orders).getOrdersByCustomerId(1L);
    }

    /**
     * A valid customer token does not authorize access to another customer's
     * orders. The controller must reject the request before reading the data.
     */
    @Test
    void customerCannotReadAnotherCustomersOrders() throws Exception {
        String token = userToken(1L, Role.CUSTOMER);
        mvc.perform(get("/api/v1/orders/customer/2").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orders);
    }

    /**
     * Customer credentials cannot be used to call an owner-only endpoint.
     */
    @Test
    void customerCannotReadRestaurantOrders() throws Exception {
        String token = userToken(1L, Role.CUSTOMER);
        mvc.perform(get("/api/v1/orders/restaurant/10").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orders);
    }

    /**
     * A signed token whose role no longer matches the stored user is rejected.
     * This prevents a stale token from retaining permissions after a role change.
     */
    @Test
    void changedRoleInvalidatesToken() throws Exception {
        String token = userToken(1L, Role.OWNER);
        mvc.perform(get("/api/v1/orders/restaurant/10").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(orders);
    }

    /**
     * An authenticated request with missing required order fields must return
     * a structured validation error before the service creates an order.
     */
    @Test
    void invalidOrderReturnsStructuredBadRequest() throws Exception {
        String token = userToken(1L, Role.CUSTOMER);
        mvc.perform(post("/api/v1/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":1,\"restaurantId\":10,\"itemIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/v1/orders"));
        verifyNoInteractions(orders);
    }

    /**
     * A business conflict during cancellation must remain an HTTP 409 with
     * a structured body so the client can distinguish it from authentication.
     */
    @Test
    void cancellationConflictReturnsStructuredError() throws Exception {
        String token = userToken(1L, Role.CUSTOMER);
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Only PENDING orders can be cancelled"))
                .when(orders).cancelOrder(1, 1L);
        mvc.perform(post("/api/v1/orders/1/cancellation")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        verify(orders).cancelOrder(1, 1L);
    }

    /** Creates a signed token for a user whose current persisted role is CUSTOMER. */
    private String userToken(long id, Role tokenRole) {
        User user = new User("customer", "customer@example.test", "+306900000001", "test-hash", Role.CUSTOMER);
        ReflectionTestUtils.setField(user, "id", id);
        when(users.findById(id)).thenReturn(Optional.of(user));
        return jwt.issueUserToken(id, tokenRole);
    }
}
