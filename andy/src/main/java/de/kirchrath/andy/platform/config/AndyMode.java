package de.kirchrath.andy.platform.config;

/** The edition Andy runs as: the services of the server (Kafka, Keycloak) or the local application (one process). */
public enum AndyMode {
    SERVER,
    LOCAL
}
