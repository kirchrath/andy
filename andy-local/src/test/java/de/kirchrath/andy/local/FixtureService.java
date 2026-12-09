package de.kirchrath.andy.local;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpServer;

/**
 * A "service" for the tests: it only needs the JDK. It answers every request with what it received, and closes the connection
 * without an answer on {@code /broken}.
 */
public final class FixtureService {

    private FixtureService() {
    }

    public static void main(String[] args) throws IOException {
        var port = 0;
        for (var argument : args) {
            if (argument.startsWith("--server.port=")) {
                port = Integer.parseInt(argument.substring("--server.port=".length()));
            }
        }
        var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", exchange -> {
            if (exchange.getRequestURI().getPath().equals("/broken")) {
                exchange.close();
                return;
            }
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var text = String.join(
                    "|",
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().toString(),
                    String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")),
                    String.valueOf(exchange.getRequestHeaders().getFirst("Origin")),
                    body,
                    String.join(" ", args),
                    "root=" + (FixtureService.class.getClassLoader().getResource("META-INF/spring/fixture.imports") != null));
            var bytes = text.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("X-Fixture", "yes");
            exchange.sendResponseHeaders(201, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }
}
