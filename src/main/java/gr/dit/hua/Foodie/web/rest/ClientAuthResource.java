package gr.dit.hua.Foodie.web.rest;

import gr.dit.hua.Foodie.core.security.ClientDetails;
import gr.dit.hua.Foodie.core.security.ClientDetailsService;
import gr.dit.hua.Foodie.core.security.JwtService;
import gr.dit.hua.Foodie.web.rest.model.ClientTokenRequest;
import gr.dit.hua.Foodie.web.rest.model.ClientTokenResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * REST controller handling API client authentication and JWT token issuance.
 * Role: Validates incoming client credentials via {@link ClientDetailsService} and
 * issues signed bearer tokens via {@link JwtService} for {@code /api/v1/**} access.
 */
@RestController
@RequestMapping(value = "/api/v1/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class ClientAuthResource {

    private final ClientDetailsService clientDetailsService;
    private final JwtService jwtService;

    public ClientAuthResource(final ClientDetailsService clientDetailsService, final JwtService jwtService) {
        if (clientDetailsService == null) throw new NullPointerException();
        if (jwtService == null) throw new NullPointerException();
        this.clientDetailsService = clientDetailsService;
        this.jwtService = jwtService;
    }

    /**
     * Authenticates a client and returns a Bearer JWT token, or throws {@code 401 Unauthorized}
     * if credentials are invalid.
     */
    @PostMapping("/client-tokens")
    public ClientTokenResponse clientToken(@RequestBody @Valid ClientTokenRequest clientTokenRequest) {
        final String clientId = clientTokenRequest.clientId();
        final String clientSecret = clientTokenRequest.clientSecret();

        // Step 1: Verify client credentials against the backing store
        final ClientDetails client = this.clientDetailsService.authenticate(clientId, clientSecret).orElse(null);
        if (client == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid client credentials");
        }

        // Step 2: Issue a signed JWT containing the client subject and granted roles
        final String token = this.jwtService.issue("client:" + client.id(), client.roles());
        return new ClientTokenResponse(token, "Bearer", 60 * 60);
    }
}