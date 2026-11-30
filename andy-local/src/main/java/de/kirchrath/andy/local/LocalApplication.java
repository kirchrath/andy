package de.kirchrath.andy.local;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.builder.SpringApplicationBuilder;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Starts the local edition: the embedded PostgreSQL and every service from {@code services/*.jar}, each in its own
 * class loader and on a port of the own computer.
 *
 * <p>Arguments: {@code --data=<directory>} (default {@code ./andy-data}), {@code --services=<directory>} (default
 * {@code ./services}), {@code --token=<token>} (default a random one, printed to the log), {@code --only=a,b} (only these services).
 */
public final class LocalApplication {

    /** The services in the order they start. */
    static final List<String> SERVICES =
            List.of("core", "task", "alert", "note", "appointment", "project", "mail", "kafka", "graph");

    private LocalApplication() {
    }

    public static void main(String[] args) throws Exception {
        var options = options(args);
        var data = Path.of(options.getOrDefault("data", "andy-data"));
        var services = Path.of(options.getOrDefault("services", "services"));
        var token = options.getOrDefault("token", randomToken());
        var only = options.containsKey("only") ? List.of(options.get("only").split(",")) : SERVICES;

        Files.createDirectories(data);
        var postgres = EmbeddedPostgres.builder()
                .setDataDirectory(data.resolve("postgres"))
                .setCleanDataDirectory(false)
                .setPort(0)
                .start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                postgres.close();
            } catch (IOException exception) {
                exception.printStackTrace();
            }
        }));
        System.out.println("Andy local: token " + token);

        var started = new LinkedHashMap<String, Integer>();
        for (var service : SERVICES) {
            if (!only.contains(service)) {
                continue;
            }
            var port = freePort();
            started.put(service, port);
            var arguments = arguments(service, port, token, postgres.getPostgresDatabase().getConnection().getMetaData().getURL());
            System.out.println("Andy local: starting andy-" + service + " on port " + port);
            ServiceLauncher.start(new File(services.toFile(), "andy-" + service + ".jar"), arguments.toArray(String[]::new));
        }

        var gateway = new SpringApplicationBuilder(GatewayApplication.class)
                .bannerMode(org.springframework.boot.Banner.Mode.OFF)
                .properties(
                        "server.port=" + options.getOrDefault("port", "7090"),
                        "server.address=127.0.0.1",
                        "spring.application.name=andy-local",
                        "andy.local.frontend=" + options.getOrDefault("frontend", ""))
                .initializers(context -> context.getBeanFactory().registerSingleton("servicePorts", new ServicePorts(started)))
                .run();
        gateway.registerShutdownHook();
    }

    static List<String> arguments(String service, int port, String token, String jdbcUrl) {
        var arguments = new ArrayList<String>();
        arguments.add("--server.port=" + port);
        arguments.add("--server.address=127.0.0.1");
        arguments.add("--andy.mode=local");
        arguments.add("--andy.security.local-token=" + token);
        // Spring Boot would start Kafka listeners for the event handlers and wait for a broker; the event bus runs in the process.
        arguments.add("--spring.autoconfigure.exclude=org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration");
        arguments.add("--spring.datasource.url=" + jdbcUrl + (jdbcUrl.contains("?") ? "&" : "?") + "currentSchema=andy_" + service);
        arguments.add("--spring.datasource.username=postgres");
        arguments.add("--spring.datasource.password=postgres");
        if (service.equals("core")) {
            // Until the settings of the application choose the AI (stage 3), both life areas use a local Ollama.
            arguments.add("--app.ai.providers.local.type=ollama");
            arguments.add("--app.ai.providers.local.model=llama3.2");
            arguments.add("--app.ai.areas.PERSONAL=local");
            arguments.add("--app.ai.areas.WORK=local");
        }
        return arguments;
    }

    static Map<String, String> options(String[] args) {
        var options = new LinkedHashMap<String, String>();
        for (var argument : args) {
            if (argument.startsWith("--") && argument.contains("=")) {
                var separator = argument.indexOf('=');
                options.put(argument.substring(2, separator), argument.substring(separator + 1));
            }
        }
        return options;
    }

    static int freePort() throws IOException {
        try (var socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    static String randomToken() {
        var bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
