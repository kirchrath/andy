package de.kirchrath.andy.platform.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lets a request through as the one user of the local edition when it carries the token, in the header
 * {@code Authorization: Bearer <token>}. Browsers cannot send a header with the WebSocket handshake, so only there (the path
 * is given) the token is also accepted as query parameter {@code access_token}.
 */
public class LocalTokenFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final LocalToken token;
    private final String webSocketEndpoint;

    public LocalTokenFilter(LocalToken token, String webSocketEndpoint) {
        this.token = token;
        this.webSocketEndpoint = webSocketEndpoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (token.matches(presented(request))) {
            var user = UsernamePasswordAuthenticationToken.authenticated(
                    "local", null, List.of(new SimpleGrantedAuthority("ROLE_LOCAL")));
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(user);
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }

    private String presented(HttpServletRequest request) {
        var header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER)) {
            return header.substring(BEARER.length());
        }
        return !webSocketEndpoint.isEmpty() && webSocketEndpoint.equals(request.getServletPath())
                ? request.getParameter("access_token")
                : null;
    }
}
