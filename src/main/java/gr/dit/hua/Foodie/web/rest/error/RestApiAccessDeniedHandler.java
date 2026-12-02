package gr.dit.hua.Foodie.web.rest.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

/**
 * Spring Security {@link AccessDeniedHandler} for authenticated REST API requests
 * that lack sufficient permissions/roles or data ownership.
 * Role: Writes a {@code 403 Forbidden} JSON {@link ApiError} response when authorization fails.
 */
@Component
public class RestApiAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public RestApiAccessDeniedHandler(final ObjectMapper objectMapper) {
        if (objectMapper == null) throw new NullPointerException();
        this.objectMapper = objectMapper;
    }

    /**
     * Serializes and writes a {@code 403 Forbidden} {@link ApiError} body to the HTTP response.
     */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException) throws IOException, ServletException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        final ApiError apiError = new ApiError(
                Instant.now(),
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                "",
                request.getRequestURI()
        );
        final String json = this.objectMapper.writeValueAsString(apiError);
        response.getWriter().write(json);
    }
}