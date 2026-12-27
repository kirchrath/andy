package de.kirchrath.andy.platform.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import tools.jackson.databind.json.JsonMapper;

class BroadcastPushTest {

    record Signal(UUID id) {
    }

    private final TenantContext context = new TenantContext("andy");
    private final JsonMapper jsonMapper = new JsonMapper();
    private final UUID tenantId = UUID.randomUUID();
    private final Signal signal = new Signal(UUID.randomUUID());
    private final Push ownBrowsers = mock(Push.class);
    private final Push otherBrowsers = mock(Push.class);
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<UUID, Object> kafkaTemplate = mock(KafkaTemplate.class);
    private final BroadcastPush sender = new BroadcastPush(ownBrowsers, kafkaTemplate, context, jsonMapper, "push");
    private final BroadcastPush other = new BroadcastPush(otherBrowsers, kafkaTemplate, context, jsonMapper, "push");

    @Test
    void thatASignalForTheTenantShouldResultIntoItOnceInEveryInstance() {
        // given
        context.runInTenant(tenantId, () -> sender.toTenant("tasks", signal));
        var broadcast = sent();

        // when
        sender.receive(broadcast);
        other.receive(broadcast);

        // then
        verify(ownBrowsers).toTenant("tasks", signal);
        verifyNoMoreInteractions(ownBrowsers);
        verify(otherBrowsers).toTenant("tasks", jsonMapper.valueToTree(signal));
        verifyNoMoreInteractions(otherBrowsers);
    }

    @Test
    void thatASignalForAUserShouldResultIntoItOnceInEveryInstance() {
        // given
        context.runInTenant(tenantId, () -> sender.toUser("someone", "notifications", signal));
        var broadcast = sent();

        // when
        sender.receive(broadcast);
        other.receive(broadcast);

        // then
        verify(ownBrowsers).toUser("someone", "notifications", signal);
        verifyNoMoreInteractions(ownBrowsers);
        verify(otherBrowsers).toUser("someone", "notifications", jsonMapper.valueToTree(signal));
        verifyNoMoreInteractions(otherBrowsers);
    }

    @Test
    void thatTwoInstancesShouldResultIntoTwoConsumerGroups() {
        // when / then
        assertThat(sender.consumerGroup()).startsWith("andy-").isNotEqualTo(other.consumerGroup());
        verifyNoInteractions(kafkaTemplate);
    }

    private PushBroadcast sent() {
        var broadcast = ArgumentCaptor.forClass(Object.class);
        verify(kafkaTemplate).send(eq("push"), any(UUID.class), broadcast.capture());
        return (PushBroadcast) broadcast.getValue();
    }
}
