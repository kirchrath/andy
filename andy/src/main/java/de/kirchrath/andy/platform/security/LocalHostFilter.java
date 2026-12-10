package de.kirchrath.andy.platform.security;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Set;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Protects the local edition against pages in the browser that talk to it (DNS rebinding, foreign websites): the {@code Host}
 * must be the own computer, and an {@code Origin} must be the own computer or one of the allowed origins. Everything else is
 * answered with {@code 403}.
 */
public class LocalHostFilter extends OncePerRequestFilter {

    private static final Set<String> LOOPBACK = Set.of("localhost", "127.0.0.1", "[::1]");

    private final List<String> allowedOrigins;

    public LocalHostFilter(List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (LOOPBACK.contains(request.getServerName().toLowerCase()) && originAllowed(request.getHeader("Origin"))) {
            chain.doFilter(request, response);
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }

    private boolean originAllowed(String origin) {
        if (origin == null || allowedOrigins.contains(origin)) {
            return true;
        }
        try {
            var uri = URI.create(origin);
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    && uri.getHost() != null
                    && LOOPBACK.contains(uri.getHost().toLowerCase());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
