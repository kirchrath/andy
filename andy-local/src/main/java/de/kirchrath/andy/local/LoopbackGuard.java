package de.kirchrath.andy.local;

import java.net.URI;
import java.util.Set;

/**
 * The gateway answers only requests that are meant for the own computer: the {@code Host} must be the own computer and an
 * {@code Origin} (if sent) must be too. This protects against DNS rebinding and foreign websites.
 */
final class LoopbackGuard {

    private static final Set<String> LOOPBACK = Set.of("localhost", "127.0.0.1", "[::1]", "::1");

    private LoopbackGuard() {
    }

    static boolean allows(String host, String origin) {
        return isLoopback(host) && (origin == null || originIsLoopback(origin));
    }

    private static boolean originIsLoopback(String origin) {
        try {
            var uri = URI.create(origin);
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) && isLoopback(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static boolean isLoopback(String host) {
        return host != null && LOOPBACK.contains(host.toLowerCase());
    }
}
