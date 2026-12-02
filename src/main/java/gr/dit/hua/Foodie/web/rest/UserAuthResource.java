package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.security.ApplicationUserDetails;
import gr.dit.hua.Foodie.core.security.JwtService;
import gr.dit.hua.Foodie.web.rest.model.UserTokenRequest;
import gr.dit.hua.Foodie.web.rest.model.UserTokenResponse;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

/**
 * - Base path: /api/v1/auth (produces JSON)
 * - Token endpoint: POST /api/v1/auth/user-tokens (consumes JSON)
 * - Token TTL property: app.jwt.ttl-minutes (converted to seconds in response)
 * - Token type: Bearer, HTTP 200 on success, HTTP 401 on authentication failure
 */
@RestController
@RequestMapping(
        value = "/api/v1/auth",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class UserAuthResource {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final long ttlMinutes;

    // Injects authentication manager, JWT service, and configured token time-to-live in minutes.
    public UserAuthResource(final AuthenticationManager authenticationManager, final JwtService jwtService, @Value("${app.jwt.ttl-minutes}") final long ttlMinutes) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.ttlMinutes = ttlMinutes;
    }

    // Authenticates user credentials and issues a signed Bearer JWT token.
    @PostMapping(value = "/user-tokens", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserTokenResponse> createUserToken(@Valid @RequestBody final UserTokenRequest request) {

        try {
            final Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    request.username(),
                                    request.password()
                            )
                    );

            final ApplicationUserDetails userDetails =
                    (ApplicationUserDetails) authentication.getPrincipal();

            final String token = jwtService.issueUserToken(
                    userDetails.userId(),
                    userDetails.role()
            );

            final UserTokenResponse response = new UserTokenResponse(
                    token,
                    "Bearer",
                    ttlMinutes * 60
            );

            return ResponseEntity.ok(response);

        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
    }
}