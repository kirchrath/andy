package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.kafka.core.KafkaTemplate;

class EventBusAutoConfigurationTest {

    @SuppressWarnings("unchecked")
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AndyPlatformAutoConfiguration.class, EventBusAutoConfiguration.class))
            .withBean(KafkaTemplate.class, () -> mock(KafkaTemplate.class));

    @Test
    void thatTheServerModeShouldResultIntoTheKafkaEventPublisherAndTheTenantHeaderForTheHandlers() {
        runner.run(context -> {
            assertThat(context.getBean(EventPublisher.class)).isInstanceOf(KafkaEventPublisher.class);
            assertThat(context).hasSingleBean(TenantHeaderRecordInterceptor.class);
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
