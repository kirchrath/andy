package de.kirchrath.andy.platform.events;

import java.util.UUID;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.config.TenancyProperties;

/**
 * The event bus of the server edition: Kafka, with the tenant as header, a consumer group per module and retry and dead
 * letter topics. The local edition brings its own {@link EventPublisher}.
 */
@AutoConfiguration(afterName = "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration")
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
@EnableKafka
@Import(RetryTopics.class)
public class EventBusAutoConfiguration {

    /** The package below which each package is a module. */
    static final String ROOT_PACKAGE = "de.kirchrath.andy";

    /** Static: it is used by the post processor that registers the handlers. */
    @Bean
    static ModuleConsumerGroups moduleConsumerGroups() {
        return new ModuleConsumerGroups(ROOT_PACKAGE);
    }

    @Bean
    @ConditionalOnMissingBean(EventPublisher.class)
    EventPublisher kafkaEventPublisher(
            KafkaTemplate<UUID, Object> kafkaTemplate, TenantContext context, TenancyProperties properties,
            CurrentUser currentUser) {
        return new KafkaEventPublisher(kafkaTemplate, context, properties.header(), currentUser, properties.userHeader());
    }

    @Bean
    DeadLetterReader deadLetterReader(TenancyProperties properties) {
        return new DeadLetterReader(properties.header());
    }

    @Bean
    TenantHeaderRecordInterceptor tenantHeaderRecordInterceptor(EventTenant eventTenant, TenancyProperties properties,
            CurrentUser currentUser) {
        return new TenantHeaderRecordInterceptor(eventTenant, properties.header(), currentUser, properties.userHeader());
    }
}
