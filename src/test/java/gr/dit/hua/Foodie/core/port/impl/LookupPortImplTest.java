package gr.dit.hua.Foodie.core.port.impl;
import gr.dit.hua.Foodie.core.model.Role;
import gr.dit.hua.Foodie.core.port.dto.LookupResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LookupPortImplTest {

    private static final String BASE_URL = "http://localhost:8081";
    private static final String USERNAME = "testuser";
    private static final String LOOKUP_URL = BASE_URL + "/api/v1/lookups/" + USERNAME;

    @Mock
    private RestTemplate restTemplate;

    private LookupPortImpl lookupPort;

    @BeforeEach
    void setUp() {
        lookupPort = new LookupPortImpl(restTemplate, BASE_URL, 2);
    }

    /**
     * A successful lookup returns the role supplied by the external service.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupReturnsRoleWhenUserIsFound() {
        // An existing user with a role must return that role.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenReturn(ResponseEntity.ok(
                        new LookupResult("+306900000001", true, USERNAME, Role.CUSTOMER)));

        Optional<Role> result = lookupPort.lookup(USERNAME);

        assertTrue(result.isPresent());
        assertEquals(Role.CUSTOMER, result.get());
    }

    /**
     * A response without a role produces an empty lookup result.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupReturnsEmptyWhenRoleIsNull() {
        // A successful response without a role represents an empty lookup result.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenReturn(ResponseEntity.ok(
                        new LookupResult("+306900000001", true, USERNAME, null)));

        Optional<Role> result = lookupPort.lookup(USERNAME);

        assertTrue(result.isEmpty());
    }

    /**
     * An HTTP 404 lookup produces an empty result.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupReturnsEmptyWhenUserIsNotFound() {
        // HTTP 404 means the username does not exist and must not be treated as an error.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenThrow(new HttpClientErrorException(HttpStatus.NOT_FOUND));

        Optional<Role> result = lookupPort.lookup(USERNAME);

        assertTrue(result.isEmpty());

        // A 404 must not trigger additional attempts.
        verify(restTemplate, times(1)).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * A null username is rejected before an external request is made.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupRejectsNullUsername() {
        // A username is mandatory for a lookup request.
        assertThrows(NullPointerException.class,
                () -> lookupPort.lookup(null));

        verifyNoInteractions(restTemplate);
    }

    /**
     * A blank username is rejected before an external request is made.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupRejectsBlankUsername() {
        // A blank username cannot identify a user.
        assertThrows(IllegalArgumentException.class,
                () -> lookupPort.lookup(" "));

        verifyNoInteractions(restTemplate);
    }

    /**
     * The lookup builds the expected external endpoint for the username.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupUsesCorrectUrl() {
        // The username must be included in the external NOC lookup URL.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenReturn(ResponseEntity.ok(
                        new LookupResult("+306900000001", true, USERNAME, Role.CUSTOMER)));

        lookupPort.lookup(USERNAME);

        verify(restTemplate).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * A communication failure can be followed by a successful lookup within the retry limit.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupRetriesAfterCommunicationFailure() {
        // A temporary communication failure must trigger another attempt.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenThrow(new ResourceAccessException("Connection timed out"))
                .thenReturn(ResponseEntity.ok(
                        new LookupResult("+306900000001", true, USERNAME, Role.CUSTOMER)));

        Optional<Role> result = lookupPort.lookup(USERNAME);

        assertEquals(Optional.of(Role.CUSTOMER), result);

        // The second attempt succeeds, so exactly two requests are expected.
        verify(restTemplate, times(2)).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * Persistent communication failures stop after the allowed attempts.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupStopsAfterMaxRetries() {
        // All attempts fail, so the lookup must eventually throw an exception.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenThrow(new ResourceAccessException("Connection timed out"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> lookupPort.lookup(USERNAME));

        assertTrue(exception.getMessage().contains("after retries"));

        // maxRetries=2 means one initial attempt plus two retries.
        verify(restTemplate, times(3)).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * A client rejection other than not-found is surfaced without retrying.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupDoesNotRetryOnOther4xxErrors() {
        // HTTP 4xx errors other than 404 indicate a rejected request.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenThrow(new HttpClientErrorException(HttpStatus.BAD_REQUEST));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> lookupPort.lookup(USERNAME));

        assertTrue(exception.getMessage().contains("NOC lookup rejected request"));

        verify(restTemplate, times(1)).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * A missing response body is treated as an invalid external response.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupThrowsWhenResponseBodyIsNull() {
        // A successful HTTP response without a body is an invalid NOC response.
        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenReturn(ResponseEntity.ok(null));

        assertThrows(NullPointerException.class,
                () -> lookupPort.lookup(USERNAME));

        verify(restTemplate, times(1)).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * A zero retry limit still permits the initial request.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupMakesOnlyOneAttemptWhenMaxRetriesIsZero() {
        // Zero retries means the initial request is the only permitted attempt.
        LookupPortImpl portWithoutRetries =
                new LookupPortImpl(restTemplate, BASE_URL, 0);

        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenThrow(new ResourceAccessException("Connection timed out"));

        assertThrows(IllegalStateException.class,
                () -> portWithoutRetries.lookup(USERNAME));

        verify(restTemplate, times(1)).getForEntity(LOOKUP_URL, LookupResult.class);
    }

    /**
     * A negative retry configuration is clamped so it cannot produce extra attempts.
     *
     * The external HTTP client is mocked to make the result reproducible.
     */
    @Test
    void lookupTreatsNegativeMaxRetriesAsZero() {
        // Negative retry configuration must be normalized to zero.
        LookupPortImpl portWithNegativeRetries =
                new LookupPortImpl(restTemplate, BASE_URL, -5);

        when(restTemplate.getForEntity(LOOKUP_URL, LookupResult.class))
                .thenThrow(new ResourceAccessException("Connection timed out"));

        assertThrows(IllegalStateException.class,
                () -> portWithNegativeRetries.lookup(USERNAME));

        verify(restTemplate, times(1)).getForEntity(LOOKUP_URL, LookupResult.class);
    }
}