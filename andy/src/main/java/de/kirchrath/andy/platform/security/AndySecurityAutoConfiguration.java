package de.kirchrath.andy.platform.security;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * The authentication of the REST API, the same for all services. Server edition: the JWT of Keycloak. Local edition: the token
 * of the application (one user, only the own computer). The origins that may call from a browser are
 * {@code app.cors.allowed-origins}, the path of the WebSocket (if the service has one) {@code app.websocket.endpoint}; a service
 * that needs something else defines its own {@link SecurityFilterChain}.
 */
@AutoConfiguration(beforeName = {
        "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
        "org.springframework.boot.security.oauth2.server.resource.autoconfigure.web.OAuth2ResourceServerWebSecurityAutoConfiguration"})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(HttpSecurity.class)
@EnableConfigurationProperties(AndySecurityProperties.class)
public class AndySecurityAutoConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(AndySecurityAutoConfiguration.class);
    /** The paths that work without a token and without a tenant. */
    public static final String[] OPEN_PATHS = {
        "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**", "/actuator/health",
        "/actuator/health/liveness", "/oauth/callback",
        // The error dispatch of the container (e.g. the 404 of a tenant) has no sign-in any more; without it the status would turn into a 401.
        "/error"
    };
    private static final int TOKEN_BYTES = 32;

    @Bean
    @ConditionalOnMissingBean(CorsConfigurationSource.class)
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins:}") List<String> allowedOrigins) {
        var configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.addAllowedMethod(CorsConfiguration.ALL);
        configuration.addAllowedHeader(CorsConfiguration.ALL);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /** The server edition: the services are resource servers of Keycloak. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
    @ConditionalOnClass(BearerTokenResolver.class)
    static class ServerSecurity {

        @Bean
        @ConditionalOnMissingBean(SecurityFilterChain.class)
        SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .authorizeHttpRequests(requests -> requests
                            .requestMatchers(OPEN_PATHS).permitAll()
                            .anyRequest().authenticated())
                    .cors(Customizer.withDefaults())
                    .csrf(AbstractHttpConfigurer::disable)
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                    .build();
        }

        /**
         * Browsers cannot send an Authorization header with the WebSocket handshake, so only there the token is also
         * accepted as query parameter {@code access_token}. All other requests require the header.
         */
        @Bean
        @ConditionalOnMissingBean(BearerTokenResolver.class)
        @ConditionalOnProperty(prefix = "app.websocket", name = "endpoint")
        BearerTokenResolver bearerTokenResolver(@Value("${app.websocket.endpoint}") String webSocketEndpoint) {
            var headerResolver = new DefaultBearerTokenResolver();
            var queryParameterResolver = new DefaultBearerTokenResolver();
            queryParameterResolver.setAllowUriQueryParameter(true);
            return request -> webSocketEndpoint.equals(request.getServletPath())
                    ? queryParameterResolver.resolve(request)
                    : headerResolver.resolve(request);
        }
    }

    /** The local edition: one user; the request must carry the token and come from the own computer. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
    static class LocalSecurity {

        @Bean
        @ConditionalOnMissingBean(LocalToken.class)
        LocalToken localToken(AndySecurityProperties properties) {
            if (properties.localToken() != null && !properties.localToken().isBlank()) {
                return new LocalToken(properties.localToken());
            }
            var bytes = new byte[TOKEN_BYTES];
            new SecureRandom().nextBytes(bytes);
            var generated = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            LOG.warn("No andy.security.local-token is set; the token of this run (development only) is {}", generated);
            return new LocalToken(generated);
        }

        @Bean
        @ConditionalOnMissingBean(SecurityFilterChain.class)
        SecurityFilterChain securityFilterChain(
                HttpSecurity http,
                LocalToken token,
                @Value("${app.cors.allowed-origins:}") List<String> allowedOrigins,
                @Value("${app.websocket.endpoint:}") String webSocketEndpoint) throws Exception {
            return http
                    .authorizeHttpRequests(requests -> requests
                            .requestMatchers(OPEN_PATHS).permitAll()
                            .anyRequest().authenticated())
                    .cors(Customizer.withDefaults())
                    .csrf(AbstractHttpConfigurer::disable)
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .exceptionHandling(handling -> handling.authenticationEntryPoint(
                            new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                    .addFilterBefore(new LocalHostFilter(allowedOrigins), CorsFilter.class)
                    .addFilterBefore(new LocalTokenFilter(token, webSocketEndpoint), UsernamePasswordAuthenticationFilter.class)
                    .build();
        }
    }
}
