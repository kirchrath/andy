package de.kirchrath.andy.local;


import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;


/**
 * The one port of the local edition: {@code /api/andy-<service>/…} goes to the service (HTTP and WebSocket, like Traefik in the
 * stack), everything else is the user interface from the directory {@code andy.local.frontend} (if set).
 */
@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@EnableWebSocket
public class GatewayApplication implements WebSocketConfigurer {

    private final ServicePorts ports;

    /** Starts the gateway on {@code port} (0: any free one) for the given services, and calls {@code onClose} when it is closed; the user interface is served from {@code frontend} (may be empty). */
    static org.springframework.context.ConfigurableApplicationContext start(
            ServicePorts ports, int port, String frontend, org.springframework.beans.factory.DisposableBean onClose) {
        return new org.springframework.boot.builder.SpringApplicationBuilder(GatewayApplication.class)
                .bannerMode(org.springframework.boot.Banner.Mode.OFF)
                .properties(
                        "server.port=" + port,
                        "server.address=127.0.0.1",
                        "spring.application.name=andy-local",
                        "andy.local.frontend=" + frontend)
                .initializers(context -> {
                    context.getBeanFactory().registerSingleton("servicePorts", ports);
                    ((org.springframework.beans.factory.support.DefaultSingletonBeanRegistry) context.getBeanFactory())
                            .registerDisposableBean("onClose", onClose);
                })
                .run();
    }

    GatewayApplication(ServicePorts ports) {
        this.ports = ports;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new WebSocketProxy(ports), "/api/andy/ws", "/api/andy-*/ws")
                .addInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                    @Override
                    public boolean beforeHandshake(
                            org.springframework.http.server.ServerHttpRequest request,
                            org.springframework.http.server.ServerHttpResponse response,
                            org.springframework.web.socket.WebSocketHandler handler,
                            java.util.Map<String, Object> attributes) {
                        var allowed = LoopbackGuard.allows(
                                request.getURI().getHost(), request.getHeaders().getFirst("Origin"));
                        if (!allowed) {
                            response.setStatusCode(org.springframework.http.HttpStatus.FORBIDDEN);
                        }
                        return allowed;
                    }

                    @Override
                    public void afterHandshake(
                            org.springframework.http.server.ServerHttpRequest request,
                            org.springframework.http.server.ServerHttpResponse response,
                            org.springframework.web.socket.WebSocketHandler handler,
                            Exception exception) {
                        // nothing to do
                    }
                })
                .setAllowedOriginPatterns("*");
    }

    @Bean
    HttpProxy httpProxy() {
        return new HttpProxy(ports);
    }

    /**
     * A filter, not a controller: the WebSocket handshake must reach the handler of the gateway, which a controller on the same
     * paths would take away.
     */
    @Bean
    GatewayFilter gatewayFilter(HttpProxy proxy, org.springframework.core.env.Environment environment) {
        return new GatewayFilter(proxy, environment.getProperty("andy.local.frontend"));
    }
}
