
package gr.dit.hua.Foodie.web.ui;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Handles uncaught exceptions raised by MVC controllers
 * and renders the appropriate error pages.
 */
@ControllerAdvice
public class GlobalErrorHandlerControllerAdvice {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalErrorHandlerControllerAdvice.class);

    /**
     * Handles uncaught exceptions and maps them to suitable HTTP responses.
     *
     * @param exception the exception raised during request processing
     * @param request the current HTTP request
     * @param response the HTTP response to configure
     * @param model the model used by the error view
     * @return the name of the error view to render
     */
    @ExceptionHandler(Exception.class)
    public String handleAnyError(final Exception exception, final HttpServletRequest request, final HttpServletResponse response, final Model model) {
        LOGGER.error(
                "Unhandled exception while processing request '{}'",
                request.getRequestURI(),
                exception
        );

        model.addAttribute("path", request.getRequestURI());

        if (exception instanceof NoResourceFoundException) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            model.addAttribute("message", "The requested resource was not found.");
            return "error/404";
        }

        if (exception instanceof AccessDeniedException) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            model.addAttribute("message", "You are not allowed to access this resource.");
            return "error/error";
        }

        if (exception instanceof SecurityException) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("message", "Authentication is required to access this resource.");
            return "error/error";
        }

        if (exception instanceof ResponseStatusException statusException) {
            int statusCode = statusException.getStatusCode().value();
            response.setStatus(statusCode);

            if (statusCode == HttpServletResponse.SC_NOT_FOUND) {
                model.addAttribute("message", "The requested resource was not found.");
                return "error/404";
            }

            model.addAttribute("message", "The request could not be completed.");
            return "error/error";
        }

        // Do not expose internal exception details to the client.
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        model.addAttribute(
                "message",
                "An unexpected error occurred. Please try again later."
        );

        return "error/error";
    }
}
