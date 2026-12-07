package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

class TenantHeaderRecordInterceptorTest {

    private final EventTenant eventTenant = new EventTenant();
    private final TenantHeaderRecordInterceptor interceptor = new TenantHeaderRecordInterceptor(eventTenant, "andy-tenant");
    @SuppressWarnings("unchecked")
    private final Consumer<Object, Object> consumer = mock(Consumer.class);

    private ConsumerRecord<Object, Object> record() {
        return new ConsumerRecord<>("topic", 0, 0, UUID.randomUUID(), new Object());
    }

    @Test
    void thatARecordWithTenantHeaderShouldResultIntoItsTenantUntilTheRecordIsDone() {
        // given
        var tenantId = UUID.randomUUID();
        var record = record();
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));

        // when
        var intercepted = interceptor.intercept(record, consumer);

        // then
        assertThat(intercepted).isSameAs(record);
        assertThat(eventTenant.current()).contains(tenantId);
        interceptor.afterRecord(record, consumer);
        assertThat(eventTenant.current()).isEmpty();
    }

    @Test
    void thatARecordWithoutTenantHeaderShouldResultIntoNoTenantEvenAfterOneWithTenant() {
        // given
        eventTenant.set(UUID.randomUUID());

        // when
        interceptor.intercept(record(), consumer);

        // then
        assertThat(eventTenant.current()).isEmpty();
    }
}
