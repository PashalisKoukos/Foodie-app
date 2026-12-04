
package gr.dit.hua.Foodie.web.rest.model;

/**
 * Contains a bearer access token issued to an application user.
 */
public record UserTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {}
