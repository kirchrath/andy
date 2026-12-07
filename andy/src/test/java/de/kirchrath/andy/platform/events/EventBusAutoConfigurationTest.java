package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.Map;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.retrytopic.RetryTopicBeanNames;

class EventBusAutoConfigurationTest {

    @SuppressWarnings("unchecked")
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    KafkaAutoConfiguration.class, AndyPlatformAutoConfiguration.class, EventBusAutoConfiguration.class))
            .withPropertyValues("app.kafka.topics.dlt=andy_andy_dlt", "spring.kafka.listener.auto-startup=false")
            .withBean(KafkaTemplate.class, () -> mock(KafkaTemplate.class))
            .withBean(ProducerFactory.class, () -> new DefaultKafkaProducerFactory<>(
                    Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:1")));

    @Test
    void thatTheServerModeShouldResultIntoTheKafkaEventPublisherAndTheTenantHeaderForTheHandlers() {
        runner.run(context -> {
            assertThat(context.getBean(EventPublisher.class)).isInstanceOf(KafkaEventPublisher.class);
            assertThat(context).hasSingleBean(TenantHeaderRecordInterceptor.class)
                    .hasSingleBean(ModuleConsumerGroups.class)
                    .hasSingleBean(DeadLetterReader.class)
                    .hasBean(RetryTopicBeanNames.DEFAULT_KAFKA_TEMPLATE_BEAN_NAME)
                    .hasBean(RetryTopicBeanNames.DEFAULT_SCHEDULER_WRAPPER_BEAN_NAME);
        });
        runner.withPropertyValues("andy.mode=server")
                .run(context -> assertThat(context).hasSingleBean(EventPublisher.class));
    }

    @Test
    void thatTheLocalModeShouldResultIntoNoKafkaEventPublisher() {
        runner.withPropertyValues("andy.mode=local").run(context -> assertThat(context)
                .doesNotHaveBean(EventPublisher.class)
                .doesNotHaveBean(TenantHeaderRecordInterceptor.class));
    }

    @Test
    void thatAnEventPublisherOfTheServiceShouldNotBeReplaced() {
        // given
        EventPublisher own = (topic, key, event) -> {
        };

        // when / then
        runner.withBean(EventPublisher.class, () -> own).run(context -> {
            assertThat(context).hasSingleBean(EventPublisher.class);
            assertThat(context.getBean(EventPublisher.class)).isSameAs(own);
        });
    }

}
