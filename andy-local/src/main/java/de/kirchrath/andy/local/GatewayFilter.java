package de.kirchrath.andy.local;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Answers every request of the gateway that is not a WebSocket handshake: {@code /api/andy/…} and {@code /api/andy-<service>/…} are forwarded to the
 * service, everything else is a file of the user interface (or its {@code index.html}, for the routes of the single page).
 */
final class GatewayFilter extends OncePerRequestFilter {

    private static final String API = "/api/";

    private final HttpProxy proxy;
    private final Path frontend;

    GatewayFilter(HttpProxy proxy, String frontend) {
        this.proxy = proxy;
        this.frontend = frontend == null || frontend.isBlank() ? null : Path.of(frontend).toAbsolutePath().normalize();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("websocket".equalsIgnoreCase(request.getHeader("Upgrade"))) {
            chain.doFilter(request, response);
        } else if (!LoopbackGuard.allows(request.getServerName(), request.getHeader("Origin"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else {
            var path = request.getRequestURI().startsWith(API) ? request.getRequestURI().substring(API.length()) : "";
            var slash = path.indexOf('/');
            var service = ServicePorts.service(slash < 0 ? path : path.substring(0, slash));
            if (service == null) {
                serveFrontend(request, response);
            } else {
                proxy.forward(service, slash < 0 ? "/" : path.substring(slash), request, response);
            }
        }
    }

    private void serveFrontend(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (frontend == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var file = frontend.resolve(request.getRequestURI().substring(1)).normalize();
        var served = file.startsWith(frontend) && Files.isRegularFile(file) ? file : frontend.resolve("index.html");
        var type = Files.probeContentType(served);
        response.setContentType(type == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : type);
        new FileSystemResource(served).getInputStream().transferTo(response.getOutputStream());
    }
}
