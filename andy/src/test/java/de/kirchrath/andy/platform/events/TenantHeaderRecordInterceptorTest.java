package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;

class TenantHeaderRecordInterceptorTest {

    private final EventTenant eventTenant = new EventTenant();
    private final CurrentUser currentUser = new CurrentUser();
    private final TenantHeaderRecordInterceptor interceptor =
            new TenantHeaderRecordInterceptor(eventTenant, "andy-tenant", currentUser, "andy-user");
    @SuppressWarnings("unchecked")
    private final Consumer<Object, Object> consumer = mock(Consumer.class);

    private ConsumerRecord<Object, Object> record() {
        return new ConsumerRecord<>("topic", 0, 0, UUID.randomUUID(), new Object());
    }

    @Test
    void thatARecordWithTenantAndUserHeaderShouldResultIntoItsTenantAndUserUntilTheRecordIsDone() {
        // given
        var tenantId = UUID.randomUUID();
        var record = record();
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "owner-sub".getBytes(StandardCharsets.UTF_8));

        // when
        var intercepted = interceptor.intercept(record, consumer);

        // then
        assertThat(intercepted).isSameAs(record);
        assertThat(eventTenant.current()).contains(tenantId);
        assertThat(currentUser.id()).contains("owner-sub");
        interceptor.afterRecord(record, consumer);
        assertThat(eventTenant.current()).isEmpty();
        assertThat(currentUser.id()).isEmpty();
    }

    @Test
    void thatARecordWithoutHeadersShouldResultIntoNoTenantAndNoUserEvenAfterOneWithTenant() {
        // given
        eventTenant.set(UUID.randomUUID());

        // when
        interceptor.intercept(record(), consumer);

        // then
        assertThat(eventTenant.current()).isEmpty();
        assertThat(currentUser.id()).isEmpty();
    }
}
