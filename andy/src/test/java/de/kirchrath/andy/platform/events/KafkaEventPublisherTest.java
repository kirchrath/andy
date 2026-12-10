package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.TenantContext;

class KafkaEventPublisherTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<UUID, Object> kafkaTemplate = mock(KafkaTemplate.class);
    private final TenantContext context = new TenantContext("andy");
    private final CurrentUser currentUser = new CurrentUser();
    private final KafkaEventPublisher publisher =
            new KafkaEventPublisher(kafkaTemplate, context, "andy-tenant", currentUser, "andy-user");

    @SuppressWarnings("unchecked")
    private ProducerRecord<UUID, Object> sent() {
        ArgumentCaptor<ProducerRecord<UUID, Object>> captor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private void kafkaAccepts() {
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
    }

    @Test
    void thatPublishingAnEventOfATenantShouldResultIntoItSentToTheTopicWithTheKeyAndTheTenantAndUserHeaders() {
        // given
        kafkaAccepts();
        var key = UUID.randomUUID();
        var tenantId = UUID.randomUUID();
        var event = new Object();

        currentUser.setEventUser("owner-sub");

        // when
        try (var ignored = context.enterTenant(tenantId)) {
            publisher.publish("andy_task_task", key, event);
        } finally {
            currentUser.clearEventUser();
        }

        // then
        var record = sent();
        assertThat(record.topic()).isEqualTo("andy_task_task");
        assertThat(record.key()).isEqualTo(key);
        assertThat(record.value()).isSameAs(event);
        assertThat(new String(record.headers().lastHeader("andy-tenant").value(), StandardCharsets.UTF_8))
                .isEqualTo(tenantId.toString());
        assertThat(new String(record.headers().lastHeader("andy-user").value(), StandardCharsets.UTF_8))
                .isEqualTo("owner-sub");
    }

    @Test
    void thatPublishingFromTheGlobalContextWithoutUserShouldResultIntoARecordWithoutHeaders() {
        // given
        kafkaAccepts();

        // when
        context.runGlobal(() -> publisher.publish("andy_tenant_status", UUID.randomUUID(), new Object()));

        // then
        var record = sent();
        assertThat(record.headers().lastHeader("andy-tenant")).isNull();
        assertThat(record.headers().lastHeader("andy-user")).isNull();
    }

    @SuppressWarnings("unchecked")
    @Test
    void thatPublishingWithoutContextShouldResultIntoAnErrorAndNothingSent() {
        // when / then
        assertThatThrownBy(() -> publisher.publish("andy_task_task", UUID.randomUUID(), new Object()))
                .isInstanceOf(NoTenantContextException.class);
        verify(kafkaTemplate, never()).send(any(ProducerRecord.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void thatAFailingSendShouldResultIntoAnExceptionForTheCaller() {
        // given
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        // when / then
        context.runGlobal(() -> assertThatThrownBy(() -> publisher.publish("andy_task_task", UUID.randomUUID(), new Object()))
                .isInstanceOf(CompletionException.class)
                .hasRootCauseMessage("broker down"));
    }
}
