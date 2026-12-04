
package gr.dit.hua.Foodie.web.rest.model;

import jakarta.validation.constraints.NotBlank;

/**
 * Contains user credentials used to request an access token.
 */
public record UserTokenRequest(
        @NotBlank String username,
        @NotBlank String password
) {}
