package de.kirchrath.andy.platform.events;

import java.util.UUID;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.config.TenancyProperties;

/**
 * The event bus of the server edition: Kafka, with the tenant as header. The local edition brings its own
 * {@link EventPublisher}.
 */
@AutoConfiguration(afterName = "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration")
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
public class EventBusAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(EventPublisher.class)
    EventPublisher kafkaEventPublisher(
            KafkaTemplate<UUID, Object> kafkaTemplate, TenantContext context, TenancyProperties properties) {
        return new KafkaEventPublisher(kafkaTemplate, context, properties.header());
    }

    @Bean
    TenantHeaderRecordInterceptor tenantHeaderRecordInterceptor(EventTenant eventTenant, TenancyProperties properties) {
        return new TenantHeaderRecordInterceptor(eventTenant, properties.header());
    }
}
