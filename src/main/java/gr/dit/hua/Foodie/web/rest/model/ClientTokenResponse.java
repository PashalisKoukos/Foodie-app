package gr.dit.hua.Foodie.web.rest.model;

/**
 * Contains a bearer access token issued to an API client.
 */
public record ClientTokenResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {}
