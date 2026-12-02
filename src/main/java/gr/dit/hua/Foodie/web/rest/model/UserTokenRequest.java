
package gr.dit.hua.Foodie.web.rest.model;

import jakarta.validation.constraints.NotBlank;

public record UserTokenRequest(
        @NotBlank String username,
        @NotBlank String password
) {}
