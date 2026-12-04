package gr.dit.hua.Foodie.core.service.model;

import gr.dit.hua.Foodie.core.model.Role;

/**
 * Represents user information exposed to authorized API clients.
 */
public record UserView(
        Long id,
        String username,
        String email,
        String mobilePhoneNumber,
        Role role
) {}