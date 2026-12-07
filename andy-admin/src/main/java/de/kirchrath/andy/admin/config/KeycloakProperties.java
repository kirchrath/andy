package de.kirchrath.andy.admin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param serverUrl    the base URL of Keycloak, e.g. {@code http://keycloak:8080/auth}
 * @param realm        the realm of the tenants and their members
 * @param clientId     the service account client of andy-admin in that realm
 * @param clientSecret its secret
 */
@ConfigurationProperties("app.keycloak")
public record KeycloakProperties(String serverUrl, String realm, String clientId, String clientSecret) {
}
