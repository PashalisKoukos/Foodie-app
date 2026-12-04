package gr.dit.hua.Foodie.web.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Assigns a request correlation ID, exposes it to downstream calls, and logs
 * the start and completion of each HTTP request.
 */
@Component
public class RequestCorrelationFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestCorrelationFilter.class);
    private static final String HEADER = "X-Request-ID";

    /**
     * Adds a valid incoming request ID or generates one, then clears the
     * logging context after the request has been processed.
     *
     * @param request the incoming HTTP request
     * @param response the HTTP response that receives the correlation ID
     * @param filterChain the remaining filters and request handler
     * @throws ServletException if request processing fails in the filter chain
     * @throws IOException if an input or output error occurs
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull FilterChain filterChain) throws ServletException, IOException {

        String requestId = request.getHeader(HEADER);
        if (requestId == null || !requestId.matches("[A-Za-z0-9._-]{1,64}")) requestId = UUID.randomUUID().toString();

        MDC.put("requestId", requestId);
        response.setHeader(HEADER, requestId);
        LOGGER.info("request_started requestId={} method={} path={}", requestId, request.getMethod(), request.getRequestURI());

        try {
            filterChain.doFilter(request, response);
        } finally {
            LOGGER.info("request_completed requestId={} method={} path={} status={}", requestId, request.getMethod(), request.getRequestURI(), response.getStatus());
            MDC.remove("requestId");
        }
    }
}
