package de.kirchrath.andy.platform.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantMemberships;
import tools.jackson.databind.json.JsonMapper;

class PushAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(PushAutoConfiguration.class))
            .withPropertyValues("app.websocket.endpoint=/ws", "app.websocket.tenant-topics=/topic/tenants",
                    "app.websocket.user-queues=/queue/tenants", "app.kafka.topics.push=push")
            .withBean(TenantMemberships.class, () -> mock(TenantMemberships.class))
            .withBean(ActiveTenants.class, () -> mock(ActiveTenants.class))
            .withBean(TenantContext.class, () -> mock(TenantContext.class))
            .withBean(JsonMapper.class, JsonMapper::new);

    @Test
    void thatTheLocalEditionShouldResultIntoAPushWithoutKafka() {
        // given
        var local = runner.withPropertyValues("andy.mode=local");

        // when / then
        local.run(context -> assertThat(context).hasNotFailed().getBean(Push.class).isExactlyInstanceOf(StompPush.class));
    }

    @Test
    void thatTheServerEditionShouldResultIntoAPushToAllInstances() {
        // given
        var server = runner.withPropertyValues("andy.mode=server")
                .withBean(KafkaTemplate.class, () -> mock(KafkaTemplate.class));

        // when / then
        server.run(context -> assertThat(context).hasNotFailed().getBean(Push.class).isExactlyInstanceOf(BroadcastPush.class));
    }
}
