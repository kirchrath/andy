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

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Starts the local edition: the embedded PostgreSQL and every service from {@code services/*.jar}, each in its own
 * class loader and on a port of the own computer.
 *
 * <p>Arguments: {@code --data=<directory>} (default {@code ./andy-data}), {@code --services=<directory>} (default
 * {@code ./services}), {@code --token=<token>} (default a random one, printed to the log), {@code --only=a,b} (only these services), {@code --master-key=<Base64>} (default the variable {@code ANDY_MASTER_KEY}).
 */
public final class LocalApplication {

    /** The services in the order they start. */
    static final List<String> SERVICES = List.of("andy");

    /** The service that keeps its own schemas (one per tenant) in the database instead of one schema for the whole service. */
    private static final String SERVICE_WITH_OWN_SCHEMAS = "andy";

    private LocalApplication() {
    }

    public static void main(String[] args) throws Exception {
        var options = options(args);
        var data = Path.of(options.getOrDefault("data", "andy-data"));
        var services = Path.of(options.getOrDefault("services", "services"));
        var token = options.getOrDefault("token", randomToken());
        var only = services(options);
        var masterKey = masterKey(options, System.getenv("ANDY_MASTER_KEY"), only);

        Files.createDirectories(data);
        var postgresDirectory = data.resolve("postgres");
        var password = DatabasePassword.load(data.resolve("postgres.password"));
        DatabasePassword.allowStart(postgresDirectory);
        var postgres = EmbeddedPostgres.builder()
                .setDataDirectory(postgresDirectory)
                .setCleanDataDirectory(false)
                .setPort(0)
                .start();
        try (var connection = postgres.getPostgresDatabase().getConnection()) {
            DatabasePassword.secure(connection, postgresDirectory, password);
        }
        System.out.println("Andy local: token " + token);

        var gatewayPort = Integer.parseInt(options.getOrDefault("port", "7090"));
        var oauthStateSecret = randomToken();
        var started = new LinkedHashMap<String, Integer>();
        for (var service : only) {
            var port = freePort();
            started.put(service, port);
            var arguments = arguments(service, port, token, postgres.getJdbcUrl(DatabasePassword.user(), "postgres"), password, masterKey, gatewayPort, oauthStateSecret);
            System.out.println("Andy local: starting service " + service + " on port " + port);
            ServiceLauncher.start(new File(services.toFile(), jarName(service)), arguments.toArray(String[]::new));
        }

        var gateway = GatewayApplication.start(
                new ServicePorts(started),
                gatewayPort,
                options.getOrDefault("frontend", ""),
                postgres::close);
        gateway.registerShutdownHook();
    }

    /** The services to start: all of them, or those named by {@code --only=a,b} (in that order). */
    static List<String> services(Map<String, String> options) {
        return options.containsKey("only") ? List.of(options.get("only").split(",")) : SERVICES;
    }

    /** The file of a service in the services directory: {@code andy.jar} for the service andy, {@code andy-<name>.jar} for the others. */
    static String jarName(String service) {
        return service.equals(SERVICE_WITH_OWN_SCHEMAS) ? "andy.jar" : "andy-" + service + ".jar";
    }

    /** The master key that wraps the data keys of the tenants: {@code --master-key=<Base64 of 32 bytes>}, else the environment variable; only the service andy needs it. */
    static String masterKey(Map<String, String> options, String fromEnvironment, List<String> services) {
        if (!services.contains(SERVICE_WITH_OWN_SCHEMAS)) {
            return null;
        }
        var key = options.getOrDefault("master-key", fromEnvironment);
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("The master key is missing: set --master-key=<Base64 of 32 bytes> or ANDY_MASTER_KEY");
        }
        return key;
    }

    static List<String> arguments(
            String service, int port, String token, String jdbcUrl, String databasePassword, String masterKey, int gatewayPort,
            String oauthStateSecret) {
        var arguments = new ArrayList<String>();
        arguments.add("--server.port=" + port);
        arguments.add("--server.address=127.0.0.1");
        arguments.add("--andy.mode=local");
        arguments.add("--andy.security.local-token=" + token);
        // Spring Boot would start Kafka listeners for the event handlers and wait for a broker; the event bus runs in the process.
        arguments.add("--spring.autoconfigure.exclude=org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration");
        if (service.equals(SERVICE_WITH_OWN_SCHEMAS)) {
            arguments.add("--spring.datasource.url=" + jdbcUrl);
            arguments.add("--app.crypto.master-key=" + masterKey);
            // The provider leads the system browser back to the loopback address of the gateway (the app of the provider is
            // registered with it); the client ids come from app.oauth.providers.* (e.g. APP_OAUTH_PROVIDERS_GOOGLE_CLIENTID).
            arguments.add("--app.oauth.redirect-url=http://127.0.0.1:" + gatewayPort + "/api/andy/oauth/callback");
            arguments.add("--app.oauth.state-secret=" + oauthStateSecret);
        } else {
            arguments.add("--spring.datasource.url=" + jdbcUrl + (jdbcUrl.contains("?") ? "&" : "?") + "currentSchema=andy_" + service);
        }
        arguments.add("--spring.datasource.username=" + DatabasePassword.user());
        arguments.add("--spring.datasource.password=" + databasePassword);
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
