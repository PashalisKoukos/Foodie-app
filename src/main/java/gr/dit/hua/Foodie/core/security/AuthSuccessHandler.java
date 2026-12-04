package gr.dit.hua.Foodie.core.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Redirects authenticated users to the appropriate page for their role.
 */
@Component
public class AuthSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(final @NonNull HttpServletRequest request, final @NonNull HttpServletResponse response, final Authentication authentication) throws IOException {

        boolean isOwner = authentication.getAuthorities().stream().anyMatch(authority -> "ROLE_OWNER".equals(authority.getAuthority()));
        if (isOwner) {
            response.sendRedirect(request.getContextPath() + "/owner/owner_page");
        } else {
            response.sendRedirect(request.getContextPath() + "/customer/customer_page");
        }
    }
}