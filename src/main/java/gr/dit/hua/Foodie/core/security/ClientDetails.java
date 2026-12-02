package gr.dit.hua.Foodie.core.security;

import java.util.Set;

/**
 * Immutable security model holding verified details of an authenticated API client.
 * Role: Carries client identifier, secret, and normalized role/permission set
 * across the authentication/token layer without exposing the JPA {@code Client} entity.</p>
 */
public record ClientDetails(
        String id,
        String secret,
        Set<String> roles
) {}