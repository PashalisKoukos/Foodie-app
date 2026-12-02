package gr.dit.hua.Foodie.core.security;

import java.util.Optional;

/**
 * Service contract for authenticating REST API (integration) clients.
 * Role: Decouples credential verification from callers (such as token endpoints
 * or services) and from the underlying persistence/lookup mechanism.
 */
public interface ClientDetailsService {

    /**
     * Authenticates an API client using its identifier and secret.
     *
     * @param id     client identifier/name
     * @param secret client secret
     * @return {@link Optional} containing {@link ClientDetails} if valid, or empty otherwise
     */
    Optional<ClientDetails> authenticate(final String id, final String secret);
}