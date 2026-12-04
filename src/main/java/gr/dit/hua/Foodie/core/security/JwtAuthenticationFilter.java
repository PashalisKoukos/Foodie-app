
package gr.dit.hua.Foodie.core.security;

import gr.dit.hua.Foodie.core.model.User;
import gr.dit.hua.Foodie.core.repository.UserRepository;

import io.jsonwebtoken.Claims;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collection;
import java.util.List;

/**
 * Authenticates REST requests using bearer JWTs.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(final JwtService jwtService, final UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        final String path = request.getServletPath();

        return path.equals("/api/v1/auth/client-tokens") || path.equals("/api/v1/auth/user-tokens");
    }


    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain) throws ServletException, IOException {
        final String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final UsernamePasswordAuthenticationToken authentication;

        try {
            final String token = header.substring(7);
            final Claims claims = jwtService.parse(token);

            final String subject = claims.getSubject();
            final String principalType =
                    claims.get("principal_type", String.class);

            if ("USER".equals(principalType)) {
                authentication = authenticateUser(subject, claims);
            } else {
                authentication = authenticateClient(subject, claims);
            }
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"invalid_token\"}");
            return;
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        // Keep authorization failures separate so forbidden requests are not reported as unauthenticated.
        filterChain.doFilter(request, response);
    }


    private UsernamePasswordAuthenticationToken authenticateUser(final String subject, final Claims claims) {

        if (subject == null || !subject.startsWith("user:")) {
            throw new IllegalArgumentException("Invalid user token subject");
        }
        final long userId = Long.parseLong(subject.substring(5));
        final User user = userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));

        final List<String> tokenRoles = getRoles(claims);

        if (tokenRoles.size() != 1
                || !tokenRoles.get(0).equals(user.getRole().name())) {
            throw new IllegalArgumentException("User role mismatch");
        }

        final ApplicationUserDetails principal =
                new ApplicationUserDetails(
                        user.getId(),
                        user.getUsername(),
                        user.getPasswordHash(),
                        user.getRole()
                );

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
        );
    }

    private UsernamePasswordAuthenticationToken authenticateClient(final String subject, final Claims claims) {

        if (subject == null || !subject.startsWith("client:")) {
            throw new IllegalArgumentException("Invalid client token subject");
        }

        final List<SimpleGrantedAuthority> authorities =
                getRoles(claims).stream()
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toList();

        final UserDetails principal =
                org.springframework.security.core.userdetails.User
                        .withUsername(subject)
                        .password("")
                        .authorities(authorities)
                        .build();

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                authorities
        );
    }

    private List<String> getRoles(final Claims claims) {
        final Object rolesClaim = claims.get("roles");
        if (!(rolesClaim instanceof Collection<?> roles) || roles.isEmpty() || roles.stream().anyMatch(role -> !(role instanceof String))) throw new IllegalArgumentException("Invalid roles claim");
        return roles.stream().map(String.class::cast).toList();
    }
}
