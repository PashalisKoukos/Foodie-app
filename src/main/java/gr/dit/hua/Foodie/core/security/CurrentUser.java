package gr.dit.hua.Foodie.core.security;

import gr.dit.hua.Foodie.core.model.Role;

/**
 * Represents the authenticated user information needed by the web layer.
 */
public record CurrentUser(
        Long userId,
        String username,
        Role role
) {}