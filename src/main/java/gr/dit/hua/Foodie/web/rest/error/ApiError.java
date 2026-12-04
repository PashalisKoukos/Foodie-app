package gr.dit.hua.Foodie.web.rest.error;

import java.time.Instant;

/**
 * Represents a structured error response returned by the REST API.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {}
