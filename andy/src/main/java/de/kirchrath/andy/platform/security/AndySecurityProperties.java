package de.kirchrath.andy.platform.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param localToken the token of the local edition ({@code andy.security.local-token}); the shell that starts the
 *                   application gives it one per start, without it the application makes one up (for development)
 */
@ConfigurationProperties("andy.security")
public record AndySecurityProperties(String localToken) {
}
