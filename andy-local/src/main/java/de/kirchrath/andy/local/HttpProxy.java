package de.kirchrath.andy.local;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Forwards a request of the gateway to a service on the own computer, as Traefik does in the stack: {@code /api/andy-<service>/x}
 * becomes {@code /x}. The {@code Origin} is not forwarded; the gateway has checked it, and the service would take the other port
 * for a foreign origin.
 */
final class HttpProxy {

    /** Headers that the HTTP client sets itself or that only apply to one connection. */
    private static final Set<String> NOT_FORWARDED =
            Set.of("host", "connection", "content-length", "origin", "expect", "upgrade", "transfer-encoding", "keep-alive");

    private static final int STREAM_BUFFER_BYTES = 8192;

    private final HttpClient client = HttpClient.newHttpClient();
    private final ServicePorts ports;

    HttpProxy(ServicePorts ports) {
        this.ports = ports;
    }

    void forward(String service, String path, HttpServletRequest request, HttpServletResponse response) throws IOException {
        var port = ports.of(service);
        if (port == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var query = request.getQueryString();
        var target = URI.create("http://127.0.0.1:" + port + path + (query == null ? "" : "?" + query));
        var builder = HttpRequest.newBuilder(target)
                .method(request.getMethod(), body(request));
        var names = request.getHeaderNames();
        while (names.hasMoreElements()) {
            var name = names.nextElement();
            if (!NOT_FORWARDED.contains(name.toLowerCase())) {
                request.getHeaders(name).asIterator().forEachRemaining(value -> builder.header(name, value));
            }
        }
        try {
            var result = client.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            response.setStatus(result.statusCode());
            result.headers().map().forEach((name, values) -> {
                if (!NOT_FORWARDED.contains(name.toLowerCase())) {
                    values.forEach(value -> response.addHeader(name, value));
                }
            });
            // Every piece is passed on at once, so that server-sent events (the answers of andy-ask) arrive while they are written.
            try (var body = result.body()) {
                var output = response.getOutputStream();
                var buffer = new byte[STREAM_BUFFER_BYTES];
                int read;
                while ((read = body.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                    output.flush();
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
        } catch (IOException exception) {
            response.sendError(HttpServletResponse.SC_BAD_GATEWAY);
        }
    }

    private static HttpRequest.BodyPublisher body(HttpServletRequest request) {
        return request.getContentLengthLong() <= 0 && request.getHeader("Transfer-Encoding") == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofInputStream(() -> {
                    try {
                        return request.getInputStream();
                    } catch (IOException exception) {
                        throw new java.io.UncheckedIOException(exception);
                    }
                });
    }
}
