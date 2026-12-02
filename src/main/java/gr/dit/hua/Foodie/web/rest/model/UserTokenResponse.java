
package gr.dit.hua.Foodie.web.rest.model;

public record UserTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {}
