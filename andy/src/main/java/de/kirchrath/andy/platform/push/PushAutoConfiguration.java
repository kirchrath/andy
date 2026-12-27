package de.kirchrath.andy.platform.push;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.tenancy.TenancyAutoConfiguration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Push to the browsers per tenant: STOMP over WebSocket at {@code app.websocket.endpoint} with a simple broker, topics per
 * tenant and user queues per tenant; a subscription needs the membership. The same in both editions.
 */
@AutoConfiguration(after = TenancyAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "app.websocket", name = "endpoint")
@ConditionalOnBean(TenantMemberships.class)
@EnableConfigurationProperties(PushProperties.class)
public class PushAutoConfiguration {

    @Bean
    TenantSubscriptionInterceptor tenantSubscriptionInterceptor(
            PushProperties properties, TenantMemberships memberships, ActiveTenants activeTenants) {
        return new TenantSubscriptionInterceptor(properties, memberships, activeTenants);
    }

    @Bean
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
    Push broadcastPush(SimpMessageSendingOperations messaging, TenantContext context, PushProperties properties,
            KafkaTemplate<UUID, Object> kafkaTemplate, JsonMapper jsonMapper, @Value("${app.kafka.topics.push}") String topic) {
        return new BroadcastPush(new StompPush(messaging, context, properties), kafkaTemplate, context, jsonMapper, topic);
    }

    @Bean
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
    Push stompPush(SimpMessageSendingOperations messaging, TenantContext context, PushProperties properties) {
        return new StompPush(messaging, context, properties);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebSocketMessageBroker
    static class Broker implements WebSocketMessageBrokerConfigurer {

        private final PushProperties properties;
        private final TenantSubscriptionInterceptor interceptor;
        private final List<String> allowedOrigins;

        Broker(PushProperties properties, TenantSubscriptionInterceptor interceptor,
                @Value("${app.cors.allowed-origins:}") List<String> allowedOrigins) {
            this.properties = properties;
            this.interceptor = interceptor;
            this.allowedOrigins = allowedOrigins;
        }

        @Override
        public void registerStompEndpoints(StompEndpointRegistry registry) {
            registry.addEndpoint(properties.endpoint()).setAllowedOrigins(allowedOrigins.toArray(String[]::new));
        }

        @Override
        public void configureMessageBroker(MessageBrokerRegistry registry) {
            registry.enableSimpleBroker(properties.tenantTopics(), properties.userQueues());
            registry.setUserDestinationPrefix(PushProperties.USER_PREFIX);
        }

        @Override
        public void configureClientInboundChannel(ChannelRegistration registration) {
            registration.interceptors(interceptor);
        }
    }
}
